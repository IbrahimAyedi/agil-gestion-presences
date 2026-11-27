package com.agil.presences.statistics;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.attendance.AttendanceRecord;
import com.agil.presences.attendance.AttendanceRecordRepository;
import com.agil.presences.attendance.AttendanceRecordRepository.ClassAttendanceAggregate;
import com.agil.presences.attendance.AttendanceRecordRepository.StudentAttendanceAggregate;
import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupDtos.ClassRef;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.ClassSessionRepository.ClassClosedSessionCount;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.statistics.StatisticsDtos.ClassStatistic;
import com.agil.presences.statistics.StatisticsDtos.HistoryEntry;
import com.agil.presences.statistics.StatisticsDtos.StatisticsView;
import com.agil.presences.statistics.StatisticsDtos.StudentHistoryView;
import com.agil.presences.statistics.StatisticsDtos.StudentStatistic;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentDtos.StudentSummary;
import com.agil.presences.student.StudentRepository;
import com.agil.presences.user.Role;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StatisticsService {

    private static final int RECENT_SESSIONS_LIMIT = 5;

    private final StudentRepository students;
    private final EnrollmentRepository enrollments;
    private final ClassSessionRepository sessions;
    private final AttendanceRecordRepository attendanceRecords;
    private final AccessPolicy accessPolicy;
    private final StatisticsProperties properties;

    public StatisticsService(
            StudentRepository students,
            EnrollmentRepository enrollments,
            ClassSessionRepository sessions,
            AttendanceRecordRepository attendanceRecords,
            AccessPolicy accessPolicy,
            StatisticsProperties properties) {
        this.students = students;
        this.enrollments = enrollments;
        this.sessions = sessions;
        this.attendanceRecords = attendanceRecords;
        this.accessPolicy = accessPolicy;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public StudentHistoryView getStudentHistory(Actor actor, UUID studentId, UUID classId) {
        Student student = students.findById(studentId)
            .orElseThrow(() -> BusinessException.notFound(Messages.STUDENT_NOT_FOUND));

        if (classId != null) {
            accessPolicy.requireClass(actor, classId);
        }

        List<UUID> allowedClassIds = classId != null
            ? List.of(classId)
            : accessPolicy.visibleClassIds(actor);

        if (actor.is(Role.ENSEIGNANT)) {
            boolean inScope = !allowedClassIds.isEmpty()
                && (enrollments.existsForStudentInClasses(studentId, allowedClassIds)
                    || sessions.existsWithStudentInRoster(studentId, allowedClassIds));
            if (!inScope) {
                throw BusinessException.forbidden(Messages.HISTORY_FORBIDDEN);
            }
        }

        if (allowedClassIds.isEmpty()) {
            return new StudentHistoryView(StudentSummary.from(student), List.of(), AttendanceCounts.EMPTY);
        }

        List<AttendanceRecord> records = attendanceRecords.findHistory(studentId, allowedClassIds);
        List<HistoryEntry> entries = records.stream()
            .map(record -> new HistoryEntry(
                record.getSession().getId(),
                record.getSession().getClassGroup().getName(),
                record.getSession().getSubject(),
                record.getSession().getSessionDate(),
                record.getStatus(),
                record.isJustified(),
                record.getRecordedAt()))
            .toList();

        Counter closedCounter = new Counter();
        for (AttendanceRecord record : records) {
            if (record.getSession().getStatus() == SessionStatus.CLOTUREE) {
                closedCounter.sessions++;
                closedCounter.add(record.getStatus(), record.isJustified(), 1);
            }
        }

        return new StudentHistoryView(StudentSummary.from(student), entries, closedCounter.toCounts());
    }

    @Transactional(readOnly = true)
    public StatisticsView getStatistics(Actor actor, UUID classId) {
        List<ClassGroup> visibleGroups = accessPolicy.visibleClasses(actor);
        if (classId != null) {
            accessPolicy.requireClass(actor, classId);
        }

        List<ClassRef> availableClasses = visibleGroups.stream()
            .map(group -> new ClassRef(group.getId(), group.getName()))
            .toList();

        List<ClassGroup> scopedGroups = classId != null
            ? visibleGroups.stream().filter(group -> group.getId().equals(classId)).toList()
            : visibleGroups;

        Integer alertThreshold = actor.is(Role.RESPONSABLE) ? properties.absenceThreshold() : null;

        if (scopedGroups.isEmpty()) {
            return new StatisticsView(
                AttendanceCounts.EMPTY, availableClasses, List.of(), List.of(), List.of(), alertThreshold);
        }

        List<UUID> scopedIds = scopedGroups.stream().map(ClassGroup::getId).toList();
        Map<UUID, Counter> classCounters = new LinkedHashMap<>();
        for (UUID id : scopedIds) {
            classCounters.put(id, new Counter());
        }

        for (ClassClosedSessionCount row : sessions.countClosedSessionsByClass(scopedIds)) {
            Counter counter = classCounters.get(row.getClassId());
            if (counter != null) {
                counter.sessions = row.getTotal();
            }
        }

        for (ClassAttendanceAggregate agg : attendanceRecords.aggregateClosedByClass(scopedIds)) {
            Counter counter = classCounters.get(agg.getClassId());
            if (counter != null) {
                counter.add(agg.getStatus(), agg.isJustified(), agg.getTotal());
            }
        }

        List<ClassStatistic> classStats = new ArrayList<>(scopedGroups.size());
        AttendanceCounts totals = AttendanceCounts.EMPTY;
        for (ClassGroup group : scopedGroups) {
            AttendanceCounts counts = classCounters.get(group.getId()).toCounts();
            classStats.add(new ClassStatistic(group.getId(), group.getName(), counts));
            totals = totals.plus(counts);
        }

        List<StudentStatistic> studentStats = actor.is(Role.RESPONSABLE)
            ? buildStudentStatistics(scopedIds, properties.absenceThreshold())
            : List.of();

        List<SessionView> recentSessions = sessions.findRecentInClasses(scopedIds, Limit.of(RECENT_SESSIONS_LIMIT))
            .stream()
            .map(SessionView::from)
            .toList();

        return new StatisticsView(totals, availableClasses, classStats, studentStats, recentSessions, alertThreshold);
    }

    private List<StudentStatistic> buildStudentStatistics(List<UUID> scopedIds, int threshold) {
        List<StudentAttendanceAggregate> aggregates = attendanceRecords.aggregateClosedByStudent(scopedIds);
        if (aggregates.isEmpty()) {
            return List.of();
        }

        Map<UUID, Counter> studentCounters = new LinkedHashMap<>();
        Map<UUID, Set<String>> classNamesByStudent = new LinkedHashMap<>();
        for (StudentAttendanceAggregate agg : aggregates) {
            Counter counter = studentCounters.computeIfAbsent(agg.getStudentId(), ignored -> new Counter());
            counter.sessions += agg.getTotal();
            counter.add(agg.getStatus(), agg.isJustified(), agg.getTotal());
            classNamesByStudent.computeIfAbsent(agg.getStudentId(), ignored -> new LinkedHashSet<>())
                .add(agg.getClassName());
        }

        Map<UUID, Student> studentMap = students.findAllById(studentCounters.keySet()).stream()
            .collect(Collectors.toMap(Student::getId, Function.identity()));

        List<StudentStatistic> result = new ArrayList<>();
        for (Map.Entry<UUID, Counter> entry : studentCounters.entrySet()) {
            Student student = studentMap.get(entry.getKey());
            AttendanceCounts counts = entry.getValue().toCounts();
            if (student == null || counts.observations() == 0) {
                continue;
            }
            boolean atRisk = counts.absenceRate() != null && counts.absenceRate() >= threshold;
            String className = String.join(", ", classNamesByStudent.getOrDefault(entry.getKey(), Set.of()));
            result.add(new StudentStatistic(counts, StudentSummary.from(student), className, atRisk));
        }

        result.sort(Comparator.comparing(
            (StudentStatistic stat) -> stat.counts().absenceRate() == null ? 0.0 : stat.counts().absenceRate(),
            Comparator.reverseOrder()));
        return result;
    }

    private static final class Counter {
        long sessions;
        long present;
        long absent;
        long late;
        long justified;

        void add(AttendanceStatus status, boolean isJustified, long count) {
            switch (status) {
                case PRESENT -> present += count;
                case ABSENT -> {
                    absent += count;
                    if (isJustified) {
                        justified += count;
                    }
                }
                case RETARD -> late += count;
            }
        }

        AttendanceCounts toCounts() {
            long observations = present + absent + late;
            return AttendanceCounts.of(sessions, observations, present, absent, late, justified);
        }
    }
}

package com.agil.presences.attendance;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.attendance.AttendanceDtos.AttendanceEntry;
import com.agil.presences.attendance.AttendanceDtos.AttendanceRowView;
import com.agil.presences.attendance.AttendanceDtos.AttendanceSaveRequest;
import com.agil.presences.attendance.AttendanceDtos.AttendanceSheetView;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.ClassSession;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentDtos.StudentSummary;
import com.agil.presences.student.StudentRepository;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AttendanceService {

    private final ClassSessionRepository sessions;
    private final AttendanceRecordRepository attendanceRecords;
    private final EnrollmentRepository enrollments;
    private final StudentRepository students;
    private final UserAccountRepository users;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public AttendanceService(
            ClassSessionRepository sessions,
            AttendanceRecordRepository attendanceRecords,
            EnrollmentRepository enrollments,
            StudentRepository students,
            UserAccountRepository users,
            AccessPolicy accessPolicy,
            Clock clock) {
        this.sessions = sessions;
        this.attendanceRecords = attendanceRecords;
        this.enrollments = enrollments;
        this.students = students;
        this.users = users;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AttendanceSheetView getSheet(Actor actor, UUID sessionId) {
        accessPolicy.requireRole(actor, Role.ADMIN, Role.ENSEIGNANT);

        ClassSession session = sessions.findWithDetailsById(sessionId)
            .orElseThrow(() -> BusinessException.notFound(Messages.SESSION_NOT_FOUND));
        accessPolicy.requireClassAccess(actor, session.getClassGroup());

        Collection<UUID> eligibleIds = session.getStatus() == SessionStatus.PLANIFIEE
            ? enrollments.findEligibleStudentIds(session.getClassGroup().getId(), session.getSessionDate())
            : session.getRosterStudentIds();

        return buildSheetView(session.getRevision(), session.getId(), eligibleIds);
    }

    @Transactional
    public AttendanceSheetView saveSheet(Actor actor, UUID sessionId, AttendanceSaveRequest request) {
        accessPolicy.requireRole(actor, Role.ENSEIGNANT);

        // PESSIMISTIC_FORCE_INCREMENT verrouille la séance et incrémente immédiatement revision.
        ClassSession session = sessions.findByIdForAttendanceUpdate(sessionId)
            .orElseThrow(() -> BusinessException.notFound(Messages.SESSION_NOT_FOUND));
        accessPolicy.requireClassAccess(actor, session.getClassGroup());
        accessPolicy.requireSessionWriter(actor, session);

        if (session.getStatus() != SessionStatus.OUVERTE) {
            throw BusinessException.conflict(Messages.SHEET_NOT_OPEN);
        }

        int previousRevision = session.getRevision() - 1;
        if (previousRevision != request.revision()) {
            throw BusinessException.conflict(Messages.SHEET_CHANGED);
        }

        Set<UUID> roster = session.getRosterStudentIds();
        Set<UUID> seen = new HashSet<>();
        for (AttendanceEntry entry : request.rows()) {
            if (!seen.add(entry.studentId()) || !roster.contains(entry.studentId())) {
                throw BusinessException.validation(Messages.SHEET_INVALID_ROWS);
            }
        }

        UserAccount recorder = users.getReferenceById(actor.id());
        Instant now = Instant.now(clock);

        Map<UUID, Student> studentMap = students.findAllById(roster).stream()
            .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, AttendanceRecord> recordMap = attendanceRecords.findBySessionId(session.getId()).stream()
            .collect(Collectors.toMap(record -> record.getStudent().getId(), Function.identity()));

        for (AttendanceEntry entry : request.rows()) {
            AttendanceRecord existing = recordMap.get(entry.studentId());
            if (existing != null) {
                existing.changeStatus(entry.status(), now, recorder);
            } else {
                Student student = studentMap.get(entry.studentId());
                if (student == null) {
                    throw BusinessException.validation(Messages.SHEET_INVALID_ROWS);
                }
                AttendanceRecord created = attendanceRecords.save(
                    new AttendanceRecord(session, student, entry.status(), now, recorder));
                recordMap.put(entry.studentId(), created);
            }
        }

        List<AttendanceRowView> rows = toSortedRows(roster, studentMap, recordMap);
        return new AttendanceSheetView(session.getRevision(), rows);
    }

    private AttendanceSheetView buildSheetView(int revision, UUID sessionId, Collection<UUID> studentIds) {
        if (studentIds.isEmpty()) {
            return new AttendanceSheetView(revision, List.of());
        }
        Map<UUID, Student> studentMap = students.findAllById(studentIds).stream()
            .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, AttendanceRecord> recordMap = attendanceRecords.findBySessionId(sessionId).stream()
            .collect(Collectors.toMap(record -> record.getStudent().getId(), Function.identity()));
        return new AttendanceSheetView(revision, toSortedRows(studentIds, studentMap, recordMap));
    }

    private static List<AttendanceRowView> toSortedRows(
            Collection<UUID> studentIds,
            Map<UUID, Student> studentMap,
            Map<UUID, AttendanceRecord> recordMap) {
        return studentIds.stream()
            .distinct()
            .map(studentMap::get)
            .filter(student -> student != null)
            .sorted(Comparator.comparing(Student::getLastName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Student::getFirstName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Student::getRegistration, String.CASE_INSENSITIVE_ORDER))
            .map(student -> {
                AttendanceRecord record = recordMap.get(student.getId());
                if (record == null) {
                    return new AttendanceRowView(StudentSummary.from(student), null, false, null);
                }
                return new AttendanceRowView(
                    StudentSummary.from(student),
                    record.getStatus(),
                    record.isJustified(),
                    record.getRecordedAt());
            })
            .toList();
    }
}

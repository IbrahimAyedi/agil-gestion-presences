package com.agil.presences.statistics;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.attendance.AttendanceRecord;
import com.agil.presences.attendance.AttendanceRecordRepository;
import com.agil.presences.attendance.AttendanceRecordRepository.ClassAttendanceAggregate;
import com.agil.presences.attendance.AttendanceRecordRepository.StudentAttendanceAggregate;
import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.ClassSession;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.ClassSessionRepository.ClassClosedSessionCount;
import com.agil.presences.statistics.StatisticsDtos.StatisticsView;
import com.agil.presences.statistics.StatisticsDtos.StudentHistoryView;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentRepository;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StatisticsServiceTest {

    private final StudentRepository students = mock(StudentRepository.class);
    private final EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
    private final ClassSessionRepository sessions = mock(ClassSessionRepository.class);
    private final AttendanceRecordRepository attendanceRecords = mock(AttendanceRecordRepository.class);
    private final ClassGroupRepository classes = mock(ClassGroupRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(classes);
    private final StatisticsProperties properties = new StatisticsProperties(20);

    private final StatisticsService service = new StatisticsService(
        students, enrollments, sessions, attendanceRecords, accessPolicy, properties);

    private final Actor responsable = new Actor(UUID.randomUUID(), Role.RESPONSABLE);
    private final Actor admin = new Actor(UUID.randomUUID(), Role.ADMIN);
    private final UUID teacherId = UUID.randomUUID();
    private final Actor teacher = new Actor(teacherId, Role.ENSEIGNANT);

    @Test
    void statisticsHandlesEmptyScopeAndZeroObservationsWithoutNaN() {
        when(classes.findAllByOrderByNameAsc()).thenReturn(List.of());

        StatisticsView empty = service.getStatistics(responsable, null);
        assertThat(empty.totals().sessions()).isZero();
        assertThat(empty.totals().observations()).isZero();
        assertThat(empty.totals().attendanceRate()).isNull();
        assertThat(empty.totals().absenceRate()).isNull();
        assertThat(empty.alertThreshold()).isEqualTo(20);
        assertThat(empty.students()).isEmpty();
    }

    @Test
    void statisticsComputesWeightedAggregationAndInclusiveThresholdForResponsableOnly() {
        UUID c1Id = UUID.randomUUID();
        UUID c2Id = UUID.randomUUID();
        ClassGroup c1 = group(c1Id, "L3 Info");
        ClassGroup c2 = group(c2Id, "M1 Data");

        UUID sBelowId = UUID.randomUUID();
        UUID sExactId = UUID.randomUUID();
        UUID sAboveId = UUID.randomUUID();
        Student sBelow = student(sBelowId, "ETU-1", "Alice", "Martin");
        Student sExact = student(sExactId, "ETU-2", "Bob", "Dupont");
        Student sAbove = student(sAboveId, "ETU-3", "Claire", "Bernard");

        when(classes.findAllByOrderByNameAsc()).thenReturn(List.of(c1, c2));
        when(sessions.countClosedSessionsByClass(List.of(c1Id, c2Id))).thenReturn(List.of(
            classCount(c1Id, 3), classCount(c2Id, 1)));
        // c1: 4 present, 1 absent, 1 late => 6 obs (rate: 66.67% / 16.67%)
        // c2: 1 present, 1 absent, 0 late => 2 obs (rate: 50% / 50%)
        // Weighted total: 5 present, 2 absent, 1 late => 8 obs => 62.5% present, 25.0% absent
        when(attendanceRecords.aggregateClosedByClass(List.of(c1Id, c2Id))).thenReturn(List.of(
            classAgg(c1Id, AttendanceStatus.PRESENT, 4),
            classAgg(c1Id, AttendanceStatus.ABSENT, 1),
            classAgg(c1Id, AttendanceStatus.RETARD, 1),
            classAgg(c2Id, AttendanceStatus.PRESENT, 1),
            classAgg(c2Id, AttendanceStatus.ABSENT, 1)));

        // sBelow: 4 present, 1 late, 0 absent => 0% absence (atRisk=false)
        // sExact: 4 present, 1 absent => 20.0% absence (atRisk=true, inclusive)
        // sAbove: 1 present, 1 absent => 50.0% absence (atRisk=true)
        when(attendanceRecords.aggregateClosedByStudent(List.of(c1Id, c2Id))).thenReturn(List.of(
            studentAgg(sBelowId, "L3 Info", AttendanceStatus.PRESENT, 4),
            studentAgg(sBelowId, "L3 Info", AttendanceStatus.RETARD, 1),
            studentAgg(sExactId, "L3 Info", AttendanceStatus.PRESENT, 4),
            studentAgg(sExactId, "L3 Info", AttendanceStatus.ABSENT, 1),
            studentAgg(sAboveId, "M1 Data", AttendanceStatus.PRESENT, 1),
            studentAgg(sAboveId, "M1 Data", AttendanceStatus.ABSENT, 1)));
        when(students.findAllById(any())).thenReturn(List.of(sBelow, sExact, sAbove));
        when(sessions.findRecentInClasses(List.of(c1Id, c2Id), Limit.of(5))).thenReturn(List.of());

        StatisticsView respView = service.getStatistics(responsable, null);
        assertThat(respView.totals().sessions()).isEqualTo(4);
        assertThat(respView.totals().observations()).isEqualTo(8);
        assertThat(respView.totals().present()).isEqualTo(5);
        assertThat(respView.totals().absent()).isEqualTo(2);
        assertThat(respView.totals().late()).isEqualTo(1);
        assertThat(respView.totals().attendanceRate()).isEqualTo(62.5);
        assertThat(respView.totals().absenceRate()).isEqualTo(25.0);
        assertThat(respView.alertThreshold()).isEqualTo(20);
        assertThat(respView.students()).hasSize(3);
        assertThat(respView.students().get(0).student().id()).isEqualTo(sAboveId);
        assertThat(respView.students().get(0).atRisk()).isTrue();
        assertThat(respView.students().get(1).student().id()).isEqualTo(sExactId);
        assertThat(respView.students().get(1).atRisk()).isTrue();
        assertThat(respView.students().get(2).student().id()).isEqualTo(sBelowId);
        assertThat(respView.students().get(2).atRisk()).isFalse();

        StatisticsView adminView = service.getStatistics(admin, null);
        assertThat(adminView.alertThreshold()).isNull();
        assertThat(adminView.students()).isEmpty();
    }

    @Test
    void studentHistoryEnforcesTeacherScopeAndCountsClosedSessionsOnly() {
        UUID studentId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        Student s = student(studentId, "ETU-1", "Alice", "Martin");
        ClassGroup group = group(classId, "L3 Info");
        UserAccount prof = new UserAccount("Prof", "prof@agil.local", "hash", Role.ENSEIGNANT);
        ReflectionTestUtils.setField(prof, "id", teacherId);

        when(students.findById(studentId)).thenReturn(Optional.of(s));
        when(classes.findIdsAssignedTo(teacherId)).thenReturn(List.of(classId));
        when(enrollments.existsForStudentInClasses(studentId, List.of(classId))).thenReturn(false);
        when(sessions.existsWithStudentInRoster(studentId, List.of(classId))).thenReturn(false);

        assertThatThrownBy(() -> service.getStudentHistory(teacher, studentId, null))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.HISTORY_FORBIDDEN);

        when(enrollments.existsForStudentInClasses(studentId, List.of(classId))).thenReturn(true);
        ClassSession closed = new ClassSession(group, prof, LocalDate.of(2026, 11, 20),
            LocalTime.of(9, 0), LocalTime.of(11, 0), "Java");
        ReflectionTestUtils.setField(closed, "id", UUID.randomUUID());
        closed.open(List.of(studentId), Instant.parse("2026-11-20T09:00:00Z"));
        closed.close(Instant.parse("2026-11-20T11:00:00Z"));

        ClassSession open = new ClassSession(group, prof, LocalDate.of(2026, 11, 27),
            LocalTime.of(9, 0), LocalTime.of(11, 0), "Spring");
        ReflectionTestUtils.setField(open, "id", UUID.randomUUID());
        open.open(List.of(studentId), Instant.parse("2026-11-27T09:00:00Z"));

        when(attendanceRecords.findHistory(studentId, List.of(classId))).thenReturn(List.of(
            new AttendanceRecord(open, s, AttendanceStatus.ABSENT, Instant.parse("2026-11-27T09:05:00Z"), prof),
            new AttendanceRecord(closed, s, AttendanceStatus.PRESENT, Instant.parse("2026-11-20T09:05:00Z"), prof)));

        StudentHistoryView history = service.getStudentHistory(teacher, studentId, null);
        assertThat(history.entries()).hasSize(2);
        assertThat(history.totals().sessions()).isEqualTo(1);
        assertThat(history.totals().observations()).isEqualTo(1);
        assertThat(history.totals().present()).isEqualTo(1);
        assertThat(history.totals().absent()).isZero();
        assertThat(history.totals().attendanceRate()).isEqualTo(100.0);
    }

    private static ClassGroup group(UUID id, String name) {
        ClassGroup g = new ClassGroup(name, "L3", "Info");
        ReflectionTestUtils.setField(g, "id", id);
        return g;
    }

    private static Student student(UUID id, String reg, String first, String last) {
        Student s = new Student(reg, first, last, null);
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private static ClassClosedSessionCount classCount(UUID classId, long total) {
        return new ClassClosedSessionCount() {
            @Override public UUID getClassId() { return classId; }
            @Override public long getTotal() { return total; }
        };
    }

    private static ClassAttendanceAggregate classAgg(UUID classId, AttendanceStatus status, long total) {
        return new ClassAttendanceAggregate() {
            @Override public UUID getClassId() { return classId; }
            @Override public AttendanceStatus getStatus() { return status; }
            @Override public boolean isJustified() { return false; }
            @Override public long getTotal() { return total; }
        };
    }

    private static StudentAttendanceAggregate studentAgg(UUID studentId, String className, AttendanceStatus status, long total) {
        return new StudentAttendanceAggregate() {
            @Override public UUID getStudentId() { return studentId; }
            @Override public String getClassName() { return className; }
            @Override public AttendanceStatus getStatus() { return status; }
            @Override public boolean isJustified() { return false; }
            @Override public long getTotal() { return total; }
        };
    }
}

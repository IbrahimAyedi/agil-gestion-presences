package com.agil.presences.attendance;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.attendance.AttendanceDtos.AttendanceEntry;
import com.agil.presences.attendance.AttendanceDtos.AttendanceSaveRequest;
import com.agil.presences.attendance.AttendanceDtos.AttendanceSheetView;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.ClassSession;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentRepository;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AttendanceServiceTest {

    private final ClassSessionRepository sessions = mock(ClassSessionRepository.class);
    private final AttendanceRecordRepository attendanceRecords = mock(AttendanceRecordRepository.class);
    private final EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
    private final StudentRepository students = mock(StudentRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(mock(ClassGroupRepository.class));
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-27T10:15:00Z"), ZoneOffset.UTC);

    private final AttendanceService service = new AttendanceService(
        sessions, attendanceRecords, enrollments, students, users, accessPolicy, clock);

    @Test
    void saveSheetHandlesPartialSaveStaleRevisionDuplicatesAndOutOfRoster() {
        UUID teacherId = UUID.randomUUID();
        Actor teacherActor = new Actor(teacherId, Role.ENSEIGNANT);
        UUID classId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID s1Id = UUID.randomUUID();
        UUID s2Id = UUID.randomUUID();
        UUID outsideId = UUID.randomUUID();

        ClassGroup group = new ClassGroup("L3 Info", "L3", "Informatique");
        ReflectionTestUtils.setField(group, "id", classId);
        group.replaceTeachers(List.of(teacherId));
        UserAccount teacher = new UserAccount("Prof", "prof@agil.local", "hash", Role.ENSEIGNANT);
        ReflectionTestUtils.setField(teacher, "id", teacherId);

        ClassSession session = new ClassSession(group, teacher,
            LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), LocalTime.of(11, 0), "Java");
        ReflectionTestUtils.setField(session, "id", sessionId);
        session.open(List.of(s1Id, s2Id), Instant.parse("2026-11-27T09:00:00Z"));
        // Simule l'incrément immédiat effectué par PESSIMISTIC_FORCE_INCREMENT lors du chargement verrouillé.
        ReflectionTestUtils.setField(session, "revision", 2);

        Student s1 = new Student("ETU-1", "Alice", "Martin", null);
        ReflectionTestUtils.setField(s1, "id", s1Id);
        Student s2 = new Student("ETU-2", "Bob", "Bernard", null);
        ReflectionTestUtils.setField(s2, "id", s2Id);

        when(sessions.findByIdForAttendanceUpdate(sessionId)).thenReturn(Optional.of(session));
        when(users.getReferenceById(teacherId)).thenReturn(teacher);
        when(students.findAllById(any())).thenReturn(List.of(s1, s2));
        when(attendanceRecords.findBySessionId(sessionId)).thenReturn(List.of());
        when(attendanceRecords.save(any(AttendanceRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.saveSheet(teacherActor, sessionId,
            new AttendanceSaveRequest(0, List.of(new AttendanceEntry(s1Id, AttendanceStatus.PRESENT)))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SHEET_CHANGED);

        assertThatThrownBy(() -> service.saveSheet(teacherActor, sessionId,
            new AttendanceSaveRequest(1, List.of(new AttendanceEntry(outsideId, AttendanceStatus.PRESENT)))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SHEET_INVALID_ROWS);

        assertThatThrownBy(() -> service.saveSheet(teacherActor, sessionId,
            new AttendanceSaveRequest(1, List.of(
                new AttendanceEntry(s1Id, AttendanceStatus.PRESENT),
                new AttendanceEntry(s1Id, AttendanceStatus.ABSENT)))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SHEET_INVALID_ROWS);

        AttendanceSheetView sheet = service.saveSheet(teacherActor, sessionId,
            new AttendanceSaveRequest(1, List.of(new AttendanceEntry(s1Id, AttendanceStatus.PRESENT))));

        assertThat(sheet.revision()).isEqualTo(2);
        assertThat(sheet.rows()).hasSize(2);
        assertThat(sheet.rows().get(0).student().id()).isEqualTo(s2Id);
        assertThat(sheet.rows().get(0).status()).isNull();
        assertThat(sheet.rows().get(1).student().id()).isEqualTo(s1Id);
        assertThat(sheet.rows().get(1).status()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(sheet.rows().get(1).justified()).isFalse();
    }
}

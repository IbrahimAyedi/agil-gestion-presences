package com.agil.presences.session;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.attendance.AttendanceRecord;
import com.agil.presences.attendance.AttendanceRecordRepository;
import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.SessionDtos.SessionCreateRequest;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.session.SessionDtos.TransitionAction;
import com.agil.presences.session.SessionDtos.TransitionRequest;
import com.agil.presences.student.Student;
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

class SessionServiceTest {

    private final ClassSessionRepository sessions = mock(ClassSessionRepository.class);
    private final ClassGroupRepository classes = mock(ClassGroupRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
    private final AttendanceRecordRepository attendanceRecords = mock(AttendanceRecordRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(classes);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);

    private final SessionService service = new SessionService(
        sessions, classes, users, enrollments, attendanceRecords, accessPolicy, clock);

    private final UUID teacherId = UUID.randomUUID();
    private final Actor teacherActor = new Actor(teacherId, Role.ENSEIGNANT);
    private final Actor adminActor = new Actor(UUID.randomUUID(), Role.ADMIN);

    @Test
    void createSessionValidatesRoleArchiveHoursAndSaves() {
        UUID classId = UUID.randomUUID();
        ClassGroup group = new ClassGroup("L3 Info", "L3", "Informatique");
        ReflectionTestUtils.setField(group, "id", classId);
        group.replaceTeachers(List.of(teacherId));
        UserAccount teacher = new UserAccount("Prof", "prof@agil.local", "hash", Role.ENSEIGNANT);
        ReflectionTestUtils.setField(teacher, "id", teacherId);

        when(classes.findByIdForUpdate(classId)).thenReturn(Optional.of(group));
        when(users.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(sessions.save(any(ClassSession.class))).thenAnswer(inv -> {
            ClassSession s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", UUID.randomUUID());
            return s;
        });

        assertThatThrownBy(() -> service.createSession(adminActor, classId,
            new SessionCreateRequest("Java", LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), LocalTime.of(11, 0))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.ROLE_FORBIDDEN);

        assertThatThrownBy(() -> service.createSession(teacherActor, classId,
            new SessionCreateRequest("Java", LocalDate.of(2026, 11, 27), LocalTime.of(11, 0), LocalTime.of(9, 0))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.INVALID_INPUT);

        SessionView created = service.createSession(teacherActor, classId,
            new SessionCreateRequest("Java", LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), LocalTime.of(11, 0)));
        assertThat(created.status()).isEqualTo(SessionStatus.PLANIFIEE);
        assertThat(created.subject()).isEqualTo("Java");

        group.setArchived(true);
        assertThatThrownBy(() -> service.createSession(teacherActor, classId,
            new SessionCreateRequest("Java", LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), LocalTime.of(11, 0))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.CLASS_ARCHIVED);
    }

    @Test
    void transitionOpenAndCloseEnforceRosterAndCompleteness() {
        UUID classId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        ClassGroup group = new ClassGroup("L3 Info", "L3", "Informatique");
        ReflectionTestUtils.setField(group, "id", classId);
        group.replaceTeachers(List.of(teacherId));
        UserAccount teacher = new UserAccount("Prof", "prof@agil.local", "hash", Role.ENSEIGNANT);
        ReflectionTestUtils.setField(teacher, "id", teacherId);
        ClassSession session = new ClassSession(group, teacher,
            LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), LocalTime.of(11, 0), "Java");
        ReflectionTestUtils.setField(session, "id", sessionId);

        when(sessions.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(sessions.save(any(ClassSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollments.findEligibleStudentIds(classId, LocalDate.of(2026, 11, 27))).thenReturn(List.of());

        assertThatThrownBy(() -> service.transition(teacherActor, sessionId, new TransitionRequest(TransitionAction.OPEN)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SESSION_NO_ELIGIBLE);

        when(enrollments.findEligibleStudentIds(classId, LocalDate.of(2026, 11, 27))).thenReturn(List.of(studentId));
        SessionView opened = service.transition(teacherActor, sessionId, new TransitionRequest(TransitionAction.OPEN));
        assertThat(opened.status()).isEqualTo(SessionStatus.OUVERTE);

        when(attendanceRecords.findBySessionId(sessionId)).thenReturn(List.of());
        assertThatThrownBy(() -> service.transition(teacherActor, sessionId, new TransitionRequest(TransitionAction.CLOSE)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SESSION_INCOMPLETE);

        Student student = new Student("ETU-1", "Alice", "Martin", null);
        ReflectionTestUtils.setField(student, "id", studentId);
        AttendanceRecord mark = new AttendanceRecord(session, student, AttendanceStatus.PRESENT, Instant.now(clock), teacher);
        when(attendanceRecords.findBySessionId(sessionId)).thenReturn(List.of(mark));

        SessionView closed = service.transition(teacherActor, sessionId, new TransitionRequest(TransitionAction.CLOSE));
        assertThat(closed.status()).isEqualTo(SessionStatus.CLOTUREE);

        assertThatThrownBy(() -> service.transition(teacherActor, sessionId, new TransitionRequest(TransitionAction.OPEN)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SESSION_BAD_TRANSITION);
    }
}

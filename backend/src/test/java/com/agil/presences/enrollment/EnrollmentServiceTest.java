package com.agil.presences.enrollment;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.ErrorType;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentCreateRequest;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentEndRequest;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentView;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentRepository;
import com.agil.presences.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnrollmentServiceTest {

    private final EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
    private final ClassGroupRepository classes = mock(ClassGroupRepository.class);
    private final StudentRepository students = mock(StudentRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(classes);
    private final EnrollmentService service = new EnrollmentService(enrollments, classes, students, accessPolicy);

    private final Actor adminActor = new Actor(UUID.randomUUID(), Role.ADMIN);
    private final Actor teacherActor = new Actor(UUID.randomUUID(), Role.ENSEIGNANT);

    @Test
    void enrollValidatesRoleInactiveAndOverlap() {
        UUID classId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        ClassGroup activeGroup = new ClassGroup("L3 Info", "L3", "Informatique");
        ReflectionTestUtils.setField(activeGroup, "id", classId);
        Student activeStudent = new Student("ETU-1", "Alice", "Martin", null);
        ReflectionTestUtils.setField(activeStudent, "id", studentId);

        when(classes.findByIdForUpdate(classId)).thenReturn(Optional.of(activeGroup));
        when(students.findById(studentId)).thenReturn(Optional.of(activeStudent));
        when(enrollments.existsOverlapping(classId, studentId, LocalDate.of(2026, 9, 1))).thenReturn(false);
        when(enrollments.save(any(Enrollment.class))).thenAnswer(inv -> {
            Enrollment e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", UUID.randomUUID());
            return e;
        });

        EnrollmentView view = service.enroll(adminActor, classId,
            new EnrollmentCreateRequest(studentId, LocalDate.of(2026, 9, 1)));
        assertThat(view.classId()).isEqualTo(classId);
        assertThat(view.student().id()).isEqualTo(studentId);
        assertThat(view.endedOn()).isNull();

        assertThatThrownBy(() -> service.enroll(teacherActor, classId,
            new EnrollmentCreateRequest(studentId, LocalDate.of(2026, 9, 1))))
            .isInstanceOf(BusinessException.class)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);

        activeStudent.setActive(false);
        assertThatThrownBy(() -> service.enroll(adminActor, classId,
            new EnrollmentCreateRequest(studentId, LocalDate.of(2026, 9, 1))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.ENROLLMENT_INACTIVE);

        activeStudent.setActive(true);
        when(enrollments.existsOverlapping(classId, studentId, LocalDate.of(2026, 9, 1))).thenReturn(true);
        assertThatThrownBy(() -> service.enroll(adminActor, classId,
            new EnrollmentCreateRequest(studentId, LocalDate.of(2026, 9, 1))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.ENROLLMENT_OVERLAP);
    }

    @Test
    void endEnrollmentValidatesDatesAndAlreadyEnded() {
        UUID classId = UUID.randomUUID();
        UUID enrollmentId = UUID.randomUUID();
        ClassGroup group = new ClassGroup("L3 Info", "L3", "Informatique");
        ReflectionTestUtils.setField(group, "id", classId);
        Student student = new Student("ETU-1", "Alice", "Martin", null);
        ReflectionTestUtils.setField(student, "id", UUID.randomUUID());
        Enrollment enrollment = new Enrollment(group, student, LocalDate.of(2026, 9, 1));
        ReflectionTestUtils.setField(enrollment, "id", enrollmentId);

        when(classes.existsById(classId)).thenReturn(true);
        when(enrollments.findInClassWithStudent(enrollmentId, classId)).thenReturn(Optional.of(enrollment));
        when(enrollments.save(any(Enrollment.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.endEnrollment(adminActor, classId, enrollmentId,
            new EnrollmentEndRequest(LocalDate.of(2026, 8, 31))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.ENROLLMENT_END_BEFORE_START);

        EnrollmentView ended = service.endEnrollment(adminActor, classId, enrollmentId,
            new EnrollmentEndRequest(LocalDate.of(2026, 10, 15)));
        assertThat(ended.endedOn()).isEqualTo(LocalDate.of(2026, 10, 15));

        assertThatThrownBy(() -> service.endEnrollment(adminActor, classId, enrollmentId,
            new EnrollmentEndRequest(LocalDate.of(2026, 10, 20))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.ENROLLMENT_ALREADY_ENDED);
    }
}

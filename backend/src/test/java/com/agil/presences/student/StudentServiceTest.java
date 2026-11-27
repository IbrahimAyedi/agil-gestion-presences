package com.agil.presences.student;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.ErrorType;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.student.StudentDtos.StudentCreateRequest;
import com.agil.presences.student.StudentDtos.StudentUpdateRequest;
import com.agil.presences.student.StudentDtos.StudentView;
import com.agil.presences.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StudentServiceTest {

    private final StudentRepository students = mock(StudentRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(mock(ClassGroupRepository.class));
    private final StudentService service = new StudentService(students, accessPolicy);

    private final Actor adminActor = new Actor(UUID.randomUUID(), Role.ADMIN);
    private final Actor teacherActor = new Actor(UUID.randomUUID(), Role.ENSEIGNANT);
    private final Actor responsableActor = new Actor(UUID.randomUUID(), Role.RESPONSABLE);

    @Test
    void listStudentsAllowsAdminAndForbidsOtherRoles() {
        Student s = student(UUID.randomUUID(), "ETU-001", "Alice", "Martin", null, true);
        when(students.findAllByOrderByLastNameAscFirstNameAsc()).thenReturn(List.of(s));

        List<StudentView> result = service.listStudents(adminActor);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).email()).isEmpty();

        assertThatThrownBy(() -> service.listStudents(teacherActor))
            .isInstanceOf(BusinessException.class)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);
        assertThatThrownBy(() -> service.listStudents(responsableActor))
            .isInstanceOf(BusinessException.class)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);
    }

    @Test
    void createStudentNormalizesFieldsAndRejectsDuplicateRegistration() {
        when(students.existsByRegistrationIgnoreCase("ETU-001")).thenReturn(false);
        when(students.existsByRegistrationIgnoreCase("ETU-DUP")).thenReturn(true);
        when(students.save(any(Student.class))).thenAnswer(inv -> {
            Student saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        StudentView created = service.createStudent(
            adminActor,
            new StudentCreateRequest("  ETU-001 ", " Alice ", " Martin ", ""));
        assertThat(created.registration()).isEqualTo("ETU-001");
        assertThat(created.email()).isEmpty();
        assertThat(created.active()).isTrue();

        assertThatThrownBy(() -> service.createStudent(
            adminActor,
            new StudentCreateRequest("ETU-DUP", "Bob", "Dupont", "bob@etu.example")))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.REGISTRATION_TAKEN)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.CONFLICT);
    }

    @Test
    void updateStudentAppliesPartialPatchAndDeactivatesWithoutDeleting() {
        UUID id = UUID.randomUUID();
        Student existing = student(id, "ETU-001", "Alice", "Martin", "alice@etu.example", true);
        when(students.findById(id)).thenReturn(Optional.of(existing));
        when(students.findById(any())).thenAnswer(inv -> id.equals(inv.getArgument(0)) ? Optional.of(existing) : Optional.empty());
        when(students.existsByRegistrationIgnoreCaseAndIdNot("ETU-002", id)).thenReturn(false);
        when(students.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentView updated = service.updateStudent(
            adminActor, id, new StudentUpdateRequest("ETU-002", null, "Durand", "", false));

        assertThat(updated.registration()).isEqualTo("ETU-002");
        assertThat(updated.firstName()).isEqualTo("Alice");
        assertThat(updated.lastName()).isEqualTo("Durand");
        assertThat(updated.email()).isEmpty();
        assertThat(updated.active()).isFalse();

        assertThatThrownBy(() -> service.updateStudent(adminActor, UUID.randomUUID(), new StudentUpdateRequest(null, null, null, null, false)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.STUDENT_NOT_FOUND);
    }

    private static Student student(UUID id, String reg, String first, String last, String email, boolean active) {
        Student s = new Student(reg, first, last, email);
        s.setActive(active);
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }
}

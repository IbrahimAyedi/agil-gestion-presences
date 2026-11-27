package com.agil.presences.student;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.student.StudentDtos.StudentCreateRequest;
import com.agil.presences.student.StudentDtos.StudentUpdateRequest;
import com.agil.presences.student.StudentDtos.StudentView;
import com.agil.presences.user.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class StudentService {

    private final StudentRepository students;
    private final AccessPolicy accessPolicy;

    public StudentService(StudentRepository students, AccessPolicy accessPolicy) {
        this.students = students;
        this.accessPolicy = accessPolicy;
    }

    @Transactional(readOnly = true)
    public List<StudentView> listStudents(Actor actor) {
        accessPolicy.requireRole(actor, Role.ADMIN);
        return students.findAllByOrderByLastNameAscFirstNameAsc().stream()
            .map(StudentView::from)
            .toList();
    }

    @Transactional
    public StudentView createStudent(Actor actor, StudentCreateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        String registration = normalizeText(request.registration(), "registration", 2,
            "Saisissez un numéro d’inscription.");
        String firstName = normalizeText(request.firstName(), "firstName", 2,
            "Saisissez au moins 2 caractères.");
        String lastName = normalizeText(request.lastName(), "lastName", 2,
            "Saisissez au moins 2 caractères.");
        String email = normalizeOptionalEmail(request.email());

        if (students.existsByRegistrationIgnoreCase(registration)) {
            throw BusinessException.conflict(
                Messages.REGISTRATION_TAKEN,
                Map.of("registration", Messages.REGISTRATION_TAKEN_FIELD));
        }

        Student student = new Student(registration, firstName, lastName, email);
        return StudentView.from(students.save(student));
    }

    @Transactional
    public StudentView updateStudent(Actor actor, UUID id, StudentUpdateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        Student student = students.findById(id)
            .orElseThrow(() -> BusinessException.notFound(Messages.STUDENT_NOT_FOUND));

        if (request.registration() != null) {
            String registration = normalizeText(request.registration(), "registration", 2,
                "Saisissez un numéro d’inscription.");
            if (students.existsByRegistrationIgnoreCaseAndIdNot(registration, student.getId())) {
                throw BusinessException.conflict(
                    Messages.REGISTRATION_TAKEN,
                    Map.of("registration", Messages.REGISTRATION_TAKEN_FIELD));
            }
            student.setRegistration(registration);
        }
        if (request.firstName() != null) {
            student.setFirstName(normalizeText(request.firstName(), "firstName", 2,
                "Saisissez au moins 2 caractères."));
        }
        if (request.lastName() != null) {
            student.setLastName(normalizeText(request.lastName(), "lastName", 2,
                "Saisissez au moins 2 caractères."));
        }
        if (request.email() != null) {
            student.setEmail(normalizeOptionalEmail(request.email()));
        }
        if (request.active() != null) {
            student.setActive(request.active());
        }

        return StudentView.from(students.save(student));
    }

    private static String normalizeText(String value, String field, int minLength, String message) {
        String trimmed = value.trim();
        if (trimmed.length() < minLength) {
            throw BusinessException.validation(Messages.INVALID_INPUT, Map.of(field, message));
        }
        return trimmed;
    }

    private static String normalizeOptionalEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

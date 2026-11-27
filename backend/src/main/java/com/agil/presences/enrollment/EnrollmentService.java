package com.agil.presences.enrollment;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentCreateRequest;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentEndRequest;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentView;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentRepository;
import com.agil.presences.user.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final ClassGroupRepository classes;
    private final StudentRepository students;
    private final AccessPolicy accessPolicy;

    public EnrollmentService(
            EnrollmentRepository enrollments,
            ClassGroupRepository classes,
            StudentRepository students,
            AccessPolicy accessPolicy) {
        this.enrollments = enrollments;
        this.classes = classes;
        this.students = students;
        this.accessPolicy = accessPolicy;
    }

    @Transactional
    public EnrollmentView enroll(Actor actor, UUID classId, EnrollmentCreateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        // Verrouille la classe pour sérialiser les inscriptions concurrentes sur le même groupe.
        ClassGroup group = classes.findByIdForUpdate(classId)
            .orElseThrow(() -> BusinessException.notFound(Messages.CLASS_NOT_FOUND));
        Student student = students.findById(request.studentId())
            .orElseThrow(() -> BusinessException.notFound(Messages.STUDENT_NOT_FOUND));

        if (group.isArchived() || !student.isActive()) {
            throw BusinessException.conflict(Messages.ENROLLMENT_INACTIVE);
        }

        if (enrollments.existsOverlapping(group.getId(), student.getId(), request.enrolledOn())) {
            throw BusinessException.conflict(
                Messages.ENROLLMENT_OVERLAP,
                Map.of("studentId", Messages.ENROLLMENT_OVERLAP_FIELD));
        }

        Enrollment saved = enrollments.save(new Enrollment(group, student, request.enrolledOn()));
        return EnrollmentView.from(saved);
    }

    @Transactional
    public EnrollmentView endEnrollment(Actor actor, UUID classId, UUID enrollmentId, EnrollmentEndRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        if (!classes.existsById(classId)) {
            throw BusinessException.notFound(Messages.CLASS_NOT_FOUND);
        }

        Enrollment enrollment = enrollments.findInClassWithStudent(enrollmentId, classId)
            .orElseThrow(() -> BusinessException.notFound(Messages.ENROLLMENT_NOT_FOUND));

        if (enrollment.getEndedOn() != null) {
            throw BusinessException.conflict(Messages.ENROLLMENT_ALREADY_ENDED);
        }

        if (request.endedOn().isBefore(enrollment.getEnrolledOn())) {
            throw BusinessException.validation(
                Messages.ENROLLMENT_END_BEFORE_START,
                Map.of("endedOn", Messages.ENROLLMENT_END_BEFORE_START_FIELD));
        }

        enrollment.end(request.endedOn());
        return EnrollmentView.from(enrollments.save(enrollment));
    }
}

package com.agil.presences.enrollment;

import com.agil.presences.student.StudentDtos.StudentSummary;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

/** DTO des inscriptions. Type frontend : {@code Enrollment} ; schémas : enrollmentSchema, endEnrollmentSchema. */
public final class EnrollmentDtos {

    /** {@code Enrollment}. {@code endedOn} vaut null tant que l'inscription est en cours. */
    public record EnrollmentView(UUID id, UUID classId, StudentSummary student, LocalDate enrolledOn, LocalDate endedOn) {
        public static EnrollmentView from(Enrollment enrollment) {
            return new EnrollmentView(enrollment.getId(), enrollment.getClassGroup().getId(),
                StudentSummary.from(enrollment.getStudent()), enrollment.getEnrolledOn(), enrollment.getEndedOn());
        }
    }

    public record EnrollmentCreateRequest(
        @NotNull(message = "Sélectionnez un étudiant.") UUID studentId,
        @NotNull(message = "Saisissez une date valide.") LocalDate enrolledOn) {
    }

    public record EnrollmentEndRequest(@NotNull(message = "Saisissez une date valide.") LocalDate endedOn) {
    }

    private EnrollmentDtos() {
    }
}

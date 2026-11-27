package com.agil.presences.student;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** DTO des étudiants. Types frontend : {@code Student}, {@code StudentSummary}, {@code StudentInput}. */
public final class StudentDtos {

    /** {@code Student}. Le courriel absent est rendu par une chaîne vide, comme dans le mock. */
    public record StudentView(UUID id, String registration, String firstName, String lastName, String email, boolean active) {
        public static StudentView from(Student student) {
            return new StudentView(student.getId(), student.getRegistration(), student.getFirstName(),
                student.getLastName(), student.getEmail() == null ? "" : student.getEmail(), student.isActive());
        }
    }

    /** {@code StudentSummary} : identité minimale utilisée dans les feuilles, inscriptions et statistiques. */
    public record StudentSummary(UUID id, String registration, String firstName, String lastName) {
        public static StudentSummary from(Student student) {
            return new StudentSummary(student.getId(), student.getRegistration(), student.getFirstName(), student.getLastName());
        }
    }

    public record StudentCreateRequest(
        @NotBlank(message = "Saisissez un numéro d’inscription.")
        @Size(min = 2, max = 30, message = "Saisissez entre 2 et 30 caractères.") String registration,
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String firstName,
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String lastName,
        /* Chaîne vide autorisée (z.union([email, z.literal('')])). */
        @Email(message = "Saisissez une adresse électronique valide.")
        @Size(max = 160, message = "Limite de 160 caractères.") String email) {
    }

    /** PATCH : seuls les champs non nuls sont appliqués. */
    public record StudentUpdateRequest(
        @Size(min = 2, max = 30, message = "Saisissez entre 2 et 30 caractères.") String registration,
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String firstName,
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String lastName,
        @Email(message = "Saisissez une adresse électronique valide.")
        @Size(max = 160, message = "Limite de 160 caractères.") String email,
        Boolean active) {
    }

    private StudentDtos() {
    }
}

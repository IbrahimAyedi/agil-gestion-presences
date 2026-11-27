package com.agil.presences.session;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** DTO des séances. Types frontend : {@code Session}, {@code SessionInput} ; schémas : sessionSchema, transitionSchema. */
public final class SessionDtos {

    /** {@code Session}. Les heures sont au format « HH:mm » attendu par le frontend. */
    public record SessionView(
        UUID id, UUID classId, String className, UUID teacherId, String teacherName, LocalDate date,
        @JsonFormat(pattern = "HH:mm") LocalTime startsAt,
        @JsonFormat(pattern = "HH:mm") LocalTime endsAt,
        String subject, SessionStatus status) {

        /** Classe et enseignant doivent être chargés (requêtes avec join fetch du repository). */
        public static SessionView from(ClassSession session) {
            return new SessionView(session.getId(), session.getClassGroup().getId(), session.getClassGroup().getName(),
                session.getTeacher().getId(), session.getTeacher().getName(), session.getSessionDate(),
                session.getStartsAt(), session.getEndsAt(), session.getSubject(), session.getStatus());
        }
    }

    public record SessionCreateRequest(
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String subject,
        @NotNull(message = "Saisissez une date valide.") LocalDate date,
        @NotNull(message = "Saisissez une heure valide.") @JsonFormat(pattern = "HH:mm") LocalTime startsAt,
        @NotNull(message = "Saisissez une heure valide.") @JsonFormat(pattern = "HH:mm") LocalTime endsAt) {
    }

    /** Valeurs JSON « open » et « close » (transitionSchema). */
    public enum TransitionAction {
        @JsonProperty("open") OPEN,
        @JsonProperty("close") CLOSE
    }

    public record TransitionRequest(@NotNull(message = "Valeur invalide.") TransitionAction action) {
    }

    private SessionDtos() {
    }
}

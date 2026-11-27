package com.agil.presences.attendance;

import com.agil.presences.student.StudentDtos.StudentSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** DTO de la feuille de présence. Types frontend : {@code AttendanceRow}, {@code AttendanceSheet} ; schéma : attendanceSchema. */
public final class AttendanceDtos {

    /** {@code AttendanceRow}. {@code status} et {@code recordedAt} valent null tant qu'aucun statut n'est saisi. */
    public record AttendanceRowView(StudentSummary student, AttendanceStatus status, boolean justified, Instant recordedAt) {
    }

    public record AttendanceSheetView(int revision, List<AttendanceRowView> rows) {
    }

    public record AttendanceSaveRequest(
        @NotNull(message = "Valeur invalide.") @PositiveOrZero(message = "Valeur invalide.") Integer revision,
        @NotEmpty(message = "Valeur invalide.") List<@Valid @NotNull AttendanceEntry> rows) {
    }

    public record AttendanceEntry(
        @NotNull(message = "Valeur invalide.") UUID studentId,
        @NotNull(message = "Valeur invalide.") AttendanceStatus status) {
    }

    private AttendanceDtos() {
    }
}

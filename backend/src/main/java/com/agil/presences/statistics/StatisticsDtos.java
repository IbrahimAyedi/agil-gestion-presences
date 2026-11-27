package com.agil.presences.statistics;

import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroupDtos.ClassRef;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.student.StudentDtos.StudentSummary;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * DTO des statistiques et de l'historique. Types frontend : {@code Statistics}, {@code StudentStatistic},
 * {@code StudentHistory}, {@code HistoryEntry}. Les compteurs ({@code Counts}) sont mis à plat dans
 * l'objet parent ({@code Counts & {...}} côté TypeScript).
 */
public final class StatisticsDtos {

    /** {@code Counts & Pick<ClassGroup, 'id' | 'name'>}. */
    public record ClassStatistic(UUID id, String name, @JsonUnwrapped AttendanceCounts counts) {
    }

    /** {@code StudentStatistic extends Counts}. */
    public record StudentStatistic(@JsonUnwrapped AttendanceCounts counts, StudentSummary student,
                                   String className, boolean atRisk) {
    }

    /** {@code Statistics}. {@code alertThreshold} vaut null hors RESPONSABLE. */
    public record StatisticsView(AttendanceCounts totals, List<ClassRef> availableClasses, List<ClassStatistic> classes,
                                 List<StudentStatistic> students, List<SessionView> recentSessions, Integer alertThreshold) {
    }

    /** {@code HistoryEntry}. */
    public record HistoryEntry(UUID sessionId, String className, String subject, LocalDate date,
                               AttendanceStatus status, boolean justified, Instant recordedAt) {
    }

    /** {@code StudentHistory}. */
    public record StudentHistoryView(StudentSummary student, List<HistoryEntry> entries, AttendanceCounts totals) {
    }

    private StatisticsDtos() {
    }
}

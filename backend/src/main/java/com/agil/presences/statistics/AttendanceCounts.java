package com.agil.presences.statistics;

/**
 * Type frontend {@code Counts}. Règles provisoires reprises exactement du mock ({@code countAttendance}) :
 * <ul>
 *   <li>seules les séances CLOTUREE comptent ; une observation = un étudiant de la liste figée d'une séance clôturée ;</li>
 *   <li>{@code attendanceRate = present × 100 / observations} et {@code absenceRate = absent × 100 / observations} ;</li>
 *   <li>RETARD (late) n'entre dans aucun des deux taux (Q-01) : la somme des taux peut être inférieure à 100 ;</li>
 *   <li>{@code justified} est une sous-partie des absences et reste inclus dans {@code absent} (Q-02) ;</li>
 *   <li>aucun arrondi côté serveur ; taux null quand il n'y a aucune observation.</li>
 * </ul>
 */
public record AttendanceCounts(long sessions, long observations, long present, long absent, long late, long justified,
                               Double attendanceRate, Double absenceRate) {

    public static final AttendanceCounts EMPTY = of(0, 0, 0, 0, 0, 0);

    public static AttendanceCounts of(long sessions, long observations, long present, long absent, long late, long justified) {
        return new AttendanceCounts(sessions, observations, present, absent, late, justified,
            rate(present, observations), rate(absent, observations));
    }

    /** Agrégation de périmètres disjoints (les séances d'une classe n'appartiennent qu'à elle). */
    public AttendanceCounts plus(AttendanceCounts other) {
        return of(sessions + other.sessions, observations + other.observations, present + other.present,
            absent + other.absent, late + other.late, justified + other.justified);
    }

    private static Double rate(long value, long observations) {
        return observations == 0 ? null : value * 100.0 / observations;
    }
}

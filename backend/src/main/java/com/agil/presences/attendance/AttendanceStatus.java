package com.agil.presences.attendance;

/**
 * Valeurs de {@code attendance_records.status} (ck_attendance_status) et du type frontend {@code AttendanceStatus}.
 * RETARD est une catégorie distincte, ni présence ni absence dans les taux (décision Q-01).
 */
public enum AttendanceStatus {
    PRESENT,
    ABSENT,
    RETARD
}

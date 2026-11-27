package com.agil.presences.attendance;

import com.agil.presences.common.persistence.BaseEntity;
import com.agil.presences.session.ClassSession;
import com.agil.presences.student.Student;
import com.agil.presences.user.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.Objects;

/**
 * Présence d'un étudiant à une séance (table {@code attendance_records}).
 * Une seule ligne par couple séance–étudiant (uk_attendance_session_student, RM-04). L'étudiant doit faire partie
 * de la liste figée de la séance (fk_attendance_roster, contrôlée par la base).
 *
 * <p>{@code justified} reste toujours false dans le MVP (Q-02 hors périmètre). Il est conservé pour le contrat frontend.
 */
@Entity
@Table(name = "attendance_records",
    uniqueConstraints = @UniqueConstraint(name = "uk_attendance_session_student", columnNames = {"session_id", "student_id"}))
public class AttendanceRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false, updatable = false)
    private ClassSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private AttendanceStatus status;

    @Column(name = "justified", nullable = false)
    private boolean justified;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private UserAccount recordedBy;

    protected AttendanceRecord() {
        // requis par JPA
    }

    public AttendanceRecord(ClassSession session, Student student, AttendanceStatus status,
                            Instant recordedAt, UserAccount recordedBy) {
        this.session = Objects.requireNonNull(session);
        this.student = Objects.requireNonNull(student);
        this.status = Objects.requireNonNull(status);
        this.recordedAt = Objects.requireNonNull(recordedAt);
        this.recordedBy = recordedBy;
    }

    /**
     * Change le statut. Comme dans le mock (updateAttendance), {@code recordedAt} n'est mis à jour
     * que si le statut change réellement.
     *
     * @return true si le statut a changé
     */
    public boolean changeStatus(AttendanceStatus newStatus, Instant at, UserAccount by) {
        if (status == Objects.requireNonNull(newStatus)) return false;
        status = newStatus;
        justified = false;
        recordedAt = Objects.requireNonNull(at);
        recordedBy = by;
        return true;
    }

    public ClassSession getSession() { return session; }
    public Student getStudent() { return student; }
    public AttendanceStatus getStatus() { return status; }
    public boolean isJustified() { return justified; }
    public Instant getRecordedAt() { return recordedAt; }
    public UserAccount getRecordedBy() { return recordedBy; }
}

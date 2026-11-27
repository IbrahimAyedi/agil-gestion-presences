package com.agil.presences.session;

import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.common.persistence.BaseEntity;
import com.agil.presences.user.UserAccount;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Séance de cours (table {@code class_sessions}). Exposée par l'API sous le nom {@code Session}.
 *
 * <p>{@code revision} est le compteur de verrouillage optimiste JPA. Il correspond à {@code AttendanceSheet.revision}
 * du contrat. Comme dans le mock, il augmente à chaque transition et à chaque enregistrement de feuille.
 * L'enregistrement d'une feuille ne modifie pas la ligne de séance : le service la chargera alors avec
 * {@link ClassSessionRepository#findByIdForAttendanceUpdate(UUID)} ({@code PESSIMISTIC_FORCE_INCREMENT}).
 * Ce mode incrémente immédiatement, donc la nouvelle révision peut figurer dans la réponse, et il verrouille
 * la ligne pour sérialiser les enregistrements concurrents.
 * {@code OPTIMISTIC_FORCE_INCREMENT} n'incrémente qu'au commit, ce qui ne convient pas ici (vérifié par test).
 *
 * <p>{@code rosterStudentIds} (table {@code session_roster}) est la liste des étudiants admissibles,
 * figée à l'ouverture. Seuls ces étudiants peuvent recevoir une présence (fk_attendance_roster).
 */
@Entity
@Table(name = "class_sessions")
public class ClassSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false, updatable = false)
    private ClassGroup classGroup;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private UserAccount teacher;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    @Column(name = "starts_at", nullable = false)
    private LocalTime startsAt;

    /** ck_class_sessions_hours : strictement après startsAt. */
    @Column(name = "ends_at", nullable = false)
    private LocalTime endsAt;

    @Column(name = "subject", nullable = false, length = 100)
    private String subject;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SessionStatus status = SessionStatus.PLANIFIEE;

    @Version
    @Column(name = "revision", nullable = false)
    private int revision;

    @Column(name = "opened_at")
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @ElementCollection
    @CollectionTable(name = "session_roster", joinColumns = @JoinColumn(name = "session_id", nullable = false))
    @Column(name = "student_id", nullable = false)
    private Set<UUID> rosterStudentIds = new HashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ClassSession() {
        // requis par JPA
    }

    public ClassSession(ClassGroup classGroup, UserAccount teacher, LocalDate sessionDate,
                        LocalTime startsAt, LocalTime endsAt, String subject) {
        this.classGroup = Objects.requireNonNull(classGroup);
        this.teacher = Objects.requireNonNull(teacher);
        this.sessionDate = Objects.requireNonNull(sessionDate);
        this.startsAt = Objects.requireNonNull(startsAt);
        this.endsAt = Objects.requireNonNull(endsAt);
        this.subject = Objects.requireNonNull(subject);
    }

    /**
     * PLANIFIEE → OUVERTE et fige la liste des étudiants. Garde d'intégrité uniquement :
     * les règles métier et leurs messages (au moins un étudiant, droits) relèvent du service.
     */
    public void open(Collection<UUID> roster, Instant at) {
        requireStatus(SessionStatus.PLANIFIEE);
        rosterStudentIds.clear();
        rosterStudentIds.addAll(roster);
        status = SessionStatus.OUVERTE;
        openedAt = Objects.requireNonNull(at);
    }

    /** OUVERTE → CLOTUREE. La complétude de la feuille est vérifiée par le service. */
    public void close(Instant at) {
        requireStatus(SessionStatus.OUVERTE);
        status = SessionStatus.CLOTUREE;
        closedAt = Objects.requireNonNull(at);
    }

    private void requireStatus(SessionStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Transition impossible depuis l'état " + status);
        }
    }

    public ClassGroup getClassGroup() { return classGroup; }
    public UserAccount getTeacher() { return teacher; }
    public LocalDate getSessionDate() { return sessionDate; }
    public LocalTime getStartsAt() { return startsAt; }
    public LocalTime getEndsAt() { return endsAt; }
    public String getSubject() { return subject; }
    public SessionStatus getStatus() { return status; }
    public int getRevision() { return revision; }
    public Instant getOpenedAt() { return openedAt; }
    public Instant getClosedAt() { return closedAt; }
    public Instant getCreatedAt() { return createdAt; }

    /** Vue non modifiable. La liste n'est modifiée que par {@link #open(Collection, Instant)}. */
    public Set<UUID> getRosterStudentIds() { return Set.copyOf(rosterStudentIds); }
}

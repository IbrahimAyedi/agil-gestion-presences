package com.agil.presences.enrollment;

import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.common.persistence.BaseEntity;
import com.agil.presences.student.Student;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Inscription datée d'un étudiant dans une classe (table {@code enrollments}). L'historique est conservé :
 * une inscription terminée garde sa date de fin. Relations unidirectionnelles en chargement paresseux.
 *
 * <p>Période : {@code enrolledOn} inclus, {@code endedOn} exclu (même convention que le mock).
 */
@Entity
@Table(name = "enrollments")
public class Enrollment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false, updatable = false)
    private ClassGroup classGroup;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(name = "enrolled_on", nullable = false, updatable = false)
    private LocalDate enrolledOn;

    /** ck_enrollments_period : null ou postérieure ou égale à enrolledOn. */
    @Column(name = "ended_on")
    private LocalDate endedOn;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Enrollment() {
        // requis par JPA
    }

    public Enrollment(ClassGroup classGroup, Student student, LocalDate enrolledOn) {
        this.classGroup = Objects.requireNonNull(classGroup);
        this.student = Objects.requireNonNull(student);
        this.enrolledOn = Objects.requireNonNull(enrolledOn);
    }

    public ClassGroup getClassGroup() { return classGroup; }
    public Student getStudent() { return student; }
    public LocalDate getEnrolledOn() { return enrolledOn; }
    public LocalDate getEndedOn() { return endedOn; }
    public Instant getCreatedAt() { return createdAt; }

    public boolean isEnded() { return endedOn != null; }

    public void end(LocalDate endedOn) { this.endedOn = Objects.requireNonNull(endedOn); }
}

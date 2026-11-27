package com.agil.presences.student;

import com.agil.presences.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;

/** Étudiant (table {@code students}). Pas de compte applicatif (Q-10). Pas de suppression : désactivation. */
@Entity
@Table(name = "students")
public class Student extends BaseEntity {

    /** Unicité insensible à la casse garantie par l'index uk_students_registration (upper(registration)). */
    @Column(name = "registration", nullable = false, length = 30)
    private String registration;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    /** Facultatif. Le frontend envoie une chaîne vide pour « aucun courriel » : la conversion relève du service. */
    @Column(name = "email", length = 160)
    private String email;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Student() {
        // requis par JPA
    }

    public Student(String registration, String firstName, String lastName, String email) {
        this.registration = Objects.requireNonNull(registration);
        this.firstName = Objects.requireNonNull(firstName);
        this.lastName = Objects.requireNonNull(lastName);
        this.email = email;
    }

    public String getRegistration() { return registration; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setRegistration(String registration) { this.registration = Objects.requireNonNull(registration); }
    public void setFirstName(String firstName) { this.firstName = Objects.requireNonNull(firstName); }
    public void setLastName(String lastName) { this.lastName = Objects.requireNonNull(lastName); }
    public void setEmail(String email) { this.email = email; }
    public void setActive(boolean active) { this.active = active; }
}

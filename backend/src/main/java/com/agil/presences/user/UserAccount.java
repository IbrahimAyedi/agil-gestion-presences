package com.agil.presences.user;

import com.agil.presences.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;

/**
 * Compte applicatif (table {@code users}). Nommé UserAccount pour éviter la confusion avec
 * {@code org.springframework.security.core.userdetails.User}. Seul le hash du mot de passe est conservé.
 */
@Entity
@Table(name = "users")
public class UserAccount extends BaseEntity {

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** Unicité insensible à la casse garantie par l'index uk_users_email (lower(email)). */
    @Column(name = "email", nullable = false, length = 160)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserAccount() {
        // requis par JPA
    }

    public UserAccount(String name, String email, String passwordHash, Role role) {
        this.name = Objects.requireNonNull(name);
        this.email = Objects.requireNonNull(email);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.role = Objects.requireNonNull(role);
    }

    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public void setEmail(String email) { this.email = Objects.requireNonNull(email); }
    public void setPasswordHash(String passwordHash) { this.passwordHash = Objects.requireNonNull(passwordHash); }
    public void setRole(Role role) { this.role = Objects.requireNonNull(role); }
    public void setActive(boolean active) { this.active = active; }
}

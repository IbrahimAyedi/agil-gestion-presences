package com.agil.presences.classgroup;

import com.agil.presences.common.persistence.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Classe (table {@code classes}). Pas de suppression : archivage.
 *
 * <p>Les enseignants affectés (table {@code class_teachers}) sont gérés comme une collection d'identifiants.
 * Cela correspond exactement au champ {@code teacherIds} du contrat, sans charger les comptes. La clé étrangère
 * vers {@code users} reste garantie par la base. La relation est unidirectionnelle : un compte ne connaît pas ses classes.
 */
@Entity
@Table(name = "classes")
public class ClassGroup extends BaseEntity {

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "level", nullable = false, length = 100)
    private String level;

    @Column(name = "program", nullable = false, length = 100)
    private String program;

    @Column(name = "archived", nullable = false)
    private boolean archived;

    @ElementCollection
    @CollectionTable(name = "class_teachers", joinColumns = @JoinColumn(name = "class_id", nullable = false))
    @Column(name = "teacher_id", nullable = false)
    private Set<UUID> teacherIds = new HashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ClassGroup() {
        // requis par JPA
    }

    public ClassGroup(String name, String level, String program) {
        this.name = Objects.requireNonNull(name);
        this.level = Objects.requireNonNull(level);
        this.program = Objects.requireNonNull(program);
    }

    public String getName() { return name; }
    public String getLevel() { return level; }
    public String getProgram() { return program; }
    public boolean isArchived() { return archived; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    /** Vue non modifiable : utiliser {@link #replaceTeachers(Collection)}. */
    public Set<UUID> getTeacherIds() { return Set.copyOf(teacherIds); }

    public boolean hasTeacher(UUID teacherId) { return teacherIds.contains(teacherId); }

    public void replaceTeachers(Collection<UUID> ids) {
        teacherIds.clear();
        teacherIds.addAll(ids);
    }

    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public void setLevel(String level) { this.level = Objects.requireNonNull(level); }
    public void setProgram(String program) { this.program = Objects.requireNonNull(program); }
    public void setArchived(boolean archived) { this.archived = archived; }
}

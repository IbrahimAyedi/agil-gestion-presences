package com.agil.presences.classgroup;

import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentView;
import com.agil.presences.session.SessionDtos.SessionView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** DTO des classes. Types frontend : {@code ClassGroup}, {@code ClassDetail}, {@code ClassInput}. */
public final class ClassGroupDtos {

    /** {@code ClassGroup}. {@code studentCount} : inscriptions actives d'étudiants actifs à la date du jour. */
    public record ClassGroupView(UUID id, String name, String level, String program, List<UUID> teacherIds,
                                 boolean archived, int studentCount) {
        public static ClassGroupView from(ClassGroup group, long studentCount) {
            return new ClassGroupView(group.getId(), group.getName(), group.getLevel(), group.getProgram(),
                group.getTeacherIds().stream().sorted().toList(), group.isArchived(), Math.toIntExact(studentCount));
        }
    }

    /** {@code Pick<ClassGroup, 'id' | 'name'>}. */
    public record ClassRef(UUID id, String name) {
        public static ClassRef from(ClassGroup group) {
            return new ClassRef(group.getId(), group.getName());
        }
    }

    public record ClassDetailView(ClassGroupView group, List<EnrollmentView> enrollments, List<SessionView> sessions) {
    }

    public record ClassCreateRequest(
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String name,
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String level,
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String program,
        /* Facultatif, au plus un enseignant (classSchema : teacherIds.max(1)). */
        @Size(max = 1, message = "Valeur invalide.") List<@NotNull UUID> teacherIds) {
    }

    /** PATCH : seuls les champs non nuls sont appliqués. */
    public record ClassUpdateRequest(
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String name,
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String level,
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String program,
        @Size(max = 1, message = "Valeur invalide.") List<@NotNull UUID> teacherIds,
        Boolean archived) {
    }

    private ClassGroupDtos() {
    }
}

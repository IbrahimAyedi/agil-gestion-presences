package com.agil.presences.access;

import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.session.ClassSession;
import com.agil.presences.user.Role;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Règles d'accès communes, centralisées comme dans le mock (allowRole, visibleGroups, getGroup, requireSessionWriter).
 * <ul>
 *   <li>ENSEIGNANT : uniquement les classes dont il fait partie des {@code teacherIds} ;</li>
 *   <li>ADMIN et RESPONSABLE : toutes les classes ;</li>
 *   <li>une classe inconnue renvoie 404 avant tout contrôle de périmètre (403).</li>
 * </ul>
 */
@Component
public class AccessPolicy {

    private final ClassGroupRepository classes;

    public AccessPolicy(ClassGroupRepository classes) {
        this.classes = classes;
    }

    /** mock : allowRole. */
    public void requireRole(Actor actor, Role... allowed) {
        if (Arrays.stream(allowed).noneMatch(actor::is)) {
            throw BusinessException.forbidden(Messages.ROLE_FORBIDDEN);
        }
    }

    /** mock : visibleGroups. Triées par nom. */
    public List<ClassGroup> visibleClasses(Actor actor) {
        return actor.is(Role.ENSEIGNANT) ? classes.findAssignedTo(actor.id()) : classes.findAllByOrderByNameAsc();
    }

    public List<UUID> visibleClassIds(Actor actor) {
        return actor.is(Role.ENSEIGNANT) ? classes.findIdsAssignedTo(actor.id()) : classes.findAllIds();
    }

    /** mock : getGroup. 404 si inconnue, 403 si hors affectations d'un enseignant. */
    public ClassGroup requireClass(Actor actor, UUID classId) {
        ClassGroup group = classes.findById(classId).orElseThrow(() -> BusinessException.notFound(Messages.CLASS_NOT_FOUND));
        requireClassAccess(actor, group);
        return group;
    }

    public void requireClassAccess(Actor actor, ClassGroup group) {
        if (actor.is(Role.ENSEIGNANT) && !group.hasTeacher(actor.id())) {
            throw BusinessException.forbidden(Messages.CLASS_FORBIDDEN);
        }
    }

    /** mock : requireSessionWriter. Seul l'enseignant titulaire de la séance écrit. */
    public void requireSessionWriter(Actor actor, ClassSession session) {
        if (!actor.is(Role.ENSEIGNANT) || !session.getTeacher().getId().equals(actor.id())) {
            throw BusinessException.forbidden(Messages.SESSION_WRITER_ONLY);
        }
    }
}

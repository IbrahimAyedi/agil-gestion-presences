package com.agil.presences.classgroup;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroupDtos.ClassCreateRequest;
import com.agil.presences.classgroup.ClassGroupDtos.ClassDetailView;
import com.agil.presences.classgroup.ClassGroupDtos.ClassGroupView;
import com.agil.presences.classgroup.ClassGroupDtos.ClassUpdateRequest;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentView;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.enrollment.EnrollmentRepository.ClassStudentCount;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ClassGroupService {

    static final String ARCHIVE_WITH_ACTIVE_SESSIONS =
        "Impossible d’archiver une classe ayant des séances planifiées ou ouvertes.";

    private final ClassGroupRepository classes;
    private final EnrollmentRepository enrollments;
    private final ClassSessionRepository sessions;
    private final UserAccountRepository users;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public ClassGroupService(
            ClassGroupRepository classes,
            EnrollmentRepository enrollments,
            ClassSessionRepository sessions,
            UserAccountRepository users,
            AccessPolicy accessPolicy,
            Clock clock) {
        this.classes = classes;
        this.enrollments = enrollments;
        this.sessions = sessions;
        this.users = users;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ClassGroupView> listClasses(Actor actor) {
        accessPolicy.requireRole(actor, Role.ADMIN, Role.ENSEIGNANT);
        List<ClassGroup> visible = accessPolicy.visibleClasses(actor);
        if (visible.isEmpty()) {
            return List.of();
        }
        List<UUID> classIds = visible.stream().map(ClassGroup::getId).toList();
        Map<UUID, Long> counts = countActiveStudentsByClass(classIds);
        return visible.stream()
            .map(group -> ClassGroupView.from(group, counts.getOrDefault(group.getId(), 0L)))
            .toList();
    }

    @Transactional
    public ClassGroupView createClass(Actor actor, ClassCreateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        String name = normalizeText(request.name(), "name");
        String level = normalizeText(request.level(), "level");
        String program = normalizeText(request.program(), "program");

        List<UUID> requestedTeachers = request.teacherIds() == null
            ? List.of()
            : request.teacherIds().stream().distinct().toList();
        validateActiveTeachers(requestedTeachers);

        ClassGroup group = new ClassGroup(name, level, program);
        group.replaceTeachers(requestedTeachers);
        ClassGroup saved = classes.save(group);
        return ClassGroupView.from(saved, 0L);
    }

    @Transactional(readOnly = true)
    public ClassDetailView getClassDetail(Actor actor, UUID classId) {
        accessPolicy.requireRole(actor, Role.ADMIN, Role.ENSEIGNANT);
        ClassGroup group = accessPolicy.requireClass(actor, classId);

        long studentCount = countActiveStudentsByClass(List.of(classId)).getOrDefault(classId, 0L);
        List<EnrollmentView> enrollmentViews = enrollments.findByClassIdWithStudent(classId).stream()
            .map(EnrollmentView::from)
            .toList();
        List<SessionView> sessionViews = sessions.findByClassIdWithDetails(classId).stream()
            .map(SessionView::from)
            .toList();

        return new ClassDetailView(ClassGroupView.from(group, studentCount), enrollmentViews, sessionViews);
    }

    @Transactional
    public ClassGroupView updateClass(Actor actor, UUID classId, ClassUpdateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);
        ClassGroup group = classes.findByIdForUpdate(classId)
            .orElseThrow(() -> BusinessException.notFound(Messages.CLASS_NOT_FOUND));

        if (request.name() != null) {
            group.setName(normalizeText(request.name(), "name"));
        }
        if (request.level() != null) {
            group.setLevel(normalizeText(request.level(), "level"));
        }
        if (request.program() != null) {
            group.setProgram(normalizeText(request.program(), "program"));
        }
        if (request.teacherIds() != null) {
            List<UUID> requestedTeachers = request.teacherIds().stream().distinct().toList();
            Set<UUID> existingTeachers = group.getTeacherIds();
            List<UUID> addedTeachers = requestedTeachers.stream()
                .filter(id -> !existingTeachers.contains(id))
                .toList();
            validateActiveTeachers(addedTeachers);

            List<UUID> activeSessionTeachers = sessions.findTeacherIdsOfSessionsNotIn(group.getId(), SessionStatus.CLOTUREE);
            boolean removesNeededTeacher = activeSessionTeachers.stream()
                .anyMatch(teacherId -> !requestedTeachers.contains(teacherId));
            if (removesNeededTeacher) {
                throw BusinessException.conflict(Messages.TEACHER_SCOPE_CONFLICT);
            }
            group.replaceTeachers(requestedTeachers);
        }
        if (request.archived() != null) {
            if (Boolean.TRUE.equals(request.archived()) && !group.isArchived()) {
                boolean hasOpenOrPlannedSessions =
                    !sessions.findTeacherIdsOfSessionsNotIn(group.getId(), SessionStatus.CLOTUREE).isEmpty();
                if (hasOpenOrPlannedSessions) {
                    throw BusinessException.conflict(ARCHIVE_WITH_ACTIVE_SESSIONS);
                }
            }
            group.setArchived(request.archived());
        }

        ClassGroup saved = classes.save(group);
        long studentCount = countActiveStudentsByClass(List.of(saved.getId())).getOrDefault(saved.getId(), 0L);
        return ClassGroupView.from(saved, studentCount);
    }

    private void validateActiveTeachers(List<UUID> teacherIds) {
        if (teacherIds.isEmpty()) {
            return;
        }
        List<UserAccount> activeTeachers = users.findByIdInAndRoleAndActiveTrue(teacherIds, Role.ENSEIGNANT);
        if (activeTeachers.size() != teacherIds.size()) {
            throw BusinessException.validation(
                Messages.TEACHER_UNAVAILABLE,
                Map.of("teacherId", Messages.TEACHER_UNAVAILABLE_FIELD));
        }
    }

    private Map<UUID, Long> countActiveStudentsByClass(List<UUID> classIds) {
        LocalDate today = LocalDate.now(clock);
        return enrollments.countActiveStudents(classIds, today).stream()
            .collect(Collectors.toMap(ClassStudentCount::getClassId, ClassStudentCount::getTotal));
    }

    private static String normalizeText(String value, String field) {
        String trimmed = value.trim();
        if (trimmed.length() < 2) {
            throw BusinessException.validation(
                Messages.INVALID_INPUT,
                Map.of(field, "Saisissez entre 2 et 100 caractères."));
        }
        return trimmed;
    }
}

package com.agil.presences.session;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.attendance.AttendanceRecord;
import com.agil.presences.attendance.AttendanceRecordRepository;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.SessionDtos.SessionCreateRequest;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.session.SessionDtos.TransitionAction;
import com.agil.presences.session.SessionDtos.TransitionRequest;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SessionService {

    private final ClassSessionRepository sessions;
    private final ClassGroupRepository classes;
    private final UserAccountRepository users;
    private final EnrollmentRepository enrollments;
    private final AttendanceRecordRepository attendanceRecords;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public SessionService(
            ClassSessionRepository sessions,
            ClassGroupRepository classes,
            UserAccountRepository users,
            EnrollmentRepository enrollments,
            AttendanceRecordRepository attendanceRecords,
            AccessPolicy accessPolicy,
            Clock clock) {
        this.sessions = sessions;
        this.classes = classes;
        this.users = users;
        this.enrollments = enrollments;
        this.attendanceRecords = attendanceRecords;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    @Transactional
    public SessionView createSession(Actor actor, UUID classId, SessionCreateRequest request) {
        accessPolicy.requireRole(actor, Role.ENSEIGNANT);

        // Verrouille la classe pour éviter une course avec l'archivage ou la désaffectation d'enseignant.
        ClassGroup group = classes.findByIdForUpdate(classId)
            .orElseThrow(() -> BusinessException.notFound(Messages.CLASS_NOT_FOUND));
        accessPolicy.requireClassAccess(actor, group);

        if (group.isArchived()) {
            throw BusinessException.conflict(Messages.CLASS_ARCHIVED);
        }

        String subject = request.subject().trim();
        if (subject.length() < 2) {
            throw BusinessException.validation(
                Messages.INVALID_INPUT,
                Map.of("subject", "Saisissez au moins 2 caractères."));
        }
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw BusinessException.validation(
                Messages.INVALID_INPUT,
                Map.of("endsAt", Messages.SESSION_HOURS_FIELD));
        }

        UserAccount teacher = users.findById(actor.id())
            .filter(account -> account.isActive() && account.getRole() == Role.ENSEIGNANT)
            .orElseThrow(() -> BusinessException.forbidden(Messages.TEACHER_UNAVAILABLE));

        ClassSession session = new ClassSession(
            group, teacher, request.date(), request.startsAt(), request.endsAt(), subject);
        return SessionView.from(sessions.save(session));
    }

    @Transactional(readOnly = true)
    public SessionView getSession(Actor actor, UUID sessionId) {
        accessPolicy.requireRole(actor, Role.ADMIN, Role.ENSEIGNANT);
        ClassSession session = sessions.findWithDetailsById(sessionId)
            .orElseThrow(() -> BusinessException.notFound(Messages.SESSION_NOT_FOUND));
        accessPolicy.requireClassAccess(actor, session.getClassGroup());
        return SessionView.from(session);
    }

    @Transactional
    public SessionView transition(Actor actor, UUID sessionId, TransitionRequest request) {
        accessPolicy.requireRole(actor, Role.ENSEIGNANT);

        ClassSession session = sessions.findByIdForUpdate(sessionId)
            .orElseThrow(() -> BusinessException.notFound(Messages.SESSION_NOT_FOUND));
        accessPolicy.requireClassAccess(actor, session.getClassGroup());
        accessPolicy.requireSessionWriter(actor, session);

        Instant now = Instant.now(clock);
        if (request.action() == TransitionAction.OPEN) {
            if (session.getStatus() != SessionStatus.PLANIFIEE) {
                throw BusinessException.conflict(Messages.SESSION_BAD_TRANSITION);
            }
            List<UUID> eligibleIds = enrollments.findEligibleStudentIds(
                session.getClassGroup().getId(), session.getSessionDate());
            if (eligibleIds.isEmpty()) {
                throw BusinessException.conflict(Messages.SESSION_NO_ELIGIBLE);
            }
            session.open(eligibleIds, now);
        } else if (request.action() == TransitionAction.CLOSE) {
            if (session.getStatus() != SessionStatus.OUVERTE) {
                throw BusinessException.conflict(Messages.SESSION_BAD_TRANSITION);
            }
            Set<UUID> roster = session.getRosterStudentIds();
            Set<UUID> recorded = attendanceRecords.findBySessionId(session.getId()).stream()
                .map(record -> record.getStudent().getId())
                .collect(Collectors.toSet());
            if (roster.isEmpty() || !recorded.containsAll(roster)) {
                throw BusinessException.conflict(Messages.SESSION_INCOMPLETE);
            }
            session.close(now);
        }

        ClassSession saved = sessions.save(session);
        return SessionView.from(saved);
    }
}

package com.agil.presences.user;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.user.UserDtos.CreatedUserView;
import com.agil.presences.user.UserDtos.UserCreateRequest;
import com.agil.presences.user.UserDtos.UserUpdateRequest;
import com.agil.presences.user.UserDtos.UserView;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class UserService {

    static final String LAST_ADMIN_PROTECTED = "Impossible de désactiver ou rétrograder le dernier administrateur actif.";
    private static final String PASSWORD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    private static final int TEMP_PASSWORD_LENGTH = 16;

    private final UserAccountRepository users;
    private final ClassSessionRepository sessions;
    private final AccessPolicy accessPolicy;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public UserService(
            UserAccountRepository users,
            ClassSessionRepository sessions,
            AccessPolicy accessPolicy,
            PasswordEncoder passwordEncoder) {
        this.users = users;
        this.sessions = sessions;
        this.accessPolicy = accessPolicy;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserView> listUsers(Actor actor) {
        accessPolicy.requireRole(actor, Role.ADMIN);
        return users.findAllByOrderByNameAsc().stream()
            .map(UserView::from)
            .toList();
    }

    @Transactional
    public CreatedUserView createUser(Actor actor, UserCreateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        String trimmedName = request.name().trim();
        if (trimmedName.length() < 2) {
            throw BusinessException.validation(
                Messages.INVALID_INPUT,
                Map.of("name", "Saisissez entre 2 et 100 caractères."));
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            throw BusinessException.conflict(
                Messages.EMAIL_TAKEN,
                Map.of("email", Messages.EMAIL_TAKEN_FIELD));
        }

        String temporaryPassword = generateTemporaryPassword();
        UserAccount account = new UserAccount(
            trimmedName,
            normalizedEmail,
            passwordEncoder.encode(temporaryPassword),
            request.role());
        UserAccount saved = users.save(account);
        return CreatedUserView.from(saved, temporaryPassword);
    }

    @Transactional
    public UserView updateUser(Actor actor, UUID id, UserUpdateRequest request) {
        accessPolicy.requireRole(actor, Role.ADMIN);

        UserAccount account = users.findById(id)
            .orElseThrow(() -> BusinessException.notFound(Messages.USER_NOT_FOUND));

        boolean selfDeactivation = Boolean.FALSE.equals(request.active());
        boolean roleChanged = request.role() != null && request.role() != account.getRole();

        if (account.getId().equals(actor.id()) && (selfDeactivation || (request.role() != null && request.role() != actor.role()))) {
            throw BusinessException.conflict(Messages.SELF_DEMOTION);
        }

        boolean removingActiveAdmin = account.getRole() == Role.ADMIN
            && account.isActive()
            && (selfDeactivation || (request.role() != null && request.role() != Role.ADMIN));
        if (removingActiveAdmin && users.findByRoleAndActiveTrueForUpdate(Role.ADMIN).size() <= 1) {
            throw BusinessException.conflict(LAST_ADMIN_PROTECTED);
        }

        boolean leavingTeacherRole = account.getRole() == Role.ENSEIGNANT
            && (selfDeactivation || (request.role() != null && request.role() != Role.ENSEIGNANT));
        if (leavingTeacherRole && sessions.existsByTeacherIdAndStatusNot(account.getId(), SessionStatus.CLOTUREE)) {
            throw BusinessException.conflict(Messages.TEACHER_STILL_NEEDED);
        }

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.length() < 2) {
                throw BusinessException.validation(
                    Messages.INVALID_INPUT,
                    Map.of("name", "Saisissez entre 2 et 100 caractères."));
            }
            account.setName(trimmedName);
        }

        if (request.email() != null) {
            String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
            if (normalizedEmail.isEmpty()) {
                throw BusinessException.validation(
                    Messages.INVALID_INPUT,
                    Map.of("email", "Saisissez une adresse électronique valide."));
            }
            if (users.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, account.getId())) {
                throw BusinessException.conflict(
                    Messages.EMAIL_TAKEN,
                    Map.of("email", Messages.EMAIL_TAKEN_FIELD));
            }
            account.setEmail(normalizedEmail);
        }

        if (roleChanged) {
            account.setRole(request.role());
        }
        if (request.active() != null) {
            account.setActive(request.active());
        }

        return UserView.from(users.save(account));
    }

    private String generateTemporaryPassword() {
        StringBuilder sb = new StringBuilder(TEMP_PASSWORD_LENGTH);
        for (int i = 0; i < TEMP_PASSWORD_LENGTH; i++) {
            sb.append(PASSWORD_ALPHABET.charAt(random.nextInt(PASSWORD_ALPHABET.length())));
        }
        return sb.toString();
    }
}

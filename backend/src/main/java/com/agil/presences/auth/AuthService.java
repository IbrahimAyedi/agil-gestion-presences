package com.agil.presences.auth;

import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import com.agil.presences.user.UserDtos.PasswordChangeRequest;
import com.agil.presences.user.UserDtos.UserView;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class AuthService {

    static final String INVALID_CREDENTIALS = "Adresse ou mot de passe incorrect.";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserAccount authenticate(String email, String password) {
        String normalizedEmail = email.trim();
        UserAccount account = users.findByEmailIgnoreCase(normalizedEmail)
            .orElseThrow(() -> new BadCredentialsException(INVALID_CREDENTIALS));
        if (!account.isActive() || !passwordEncoder.matches(password, account.getPasswordHash())) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        return account;
    }

    @Transactional(readOnly = true)
    public UserView getSessionProfile(Actor actor) {
        UserAccount account = users.findById(actor.id())
            .filter(UserAccount::isActive)
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Session invalide."));
        return UserView.from(account);
    }

    @Transactional
    public void changePassword(Actor actor, PasswordChangeRequest request) {
        UserAccount account = users.findById(actor.id())
            .filter(UserAccount::isActive)
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Session invalide."));
        if (!passwordEncoder.matches(request.current(), account.getPasswordHash())) {
            throw BusinessException.validation(
                Messages.WRONG_PASSWORD,
                Map.of("current", Messages.WRONG_PASSWORD_FIELD));
        }
        if (request.next().equals(request.current())) {
            throw BusinessException.validation(
                Messages.INVALID_INPUT,
                Map.of("next", Messages.SAME_PASSWORD_FIELD));
        }
        account.setPasswordHash(passwordEncoder.encode(request.next()));
        users.save(account);
    }
}

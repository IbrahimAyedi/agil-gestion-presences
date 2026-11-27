package com.agil.presences.config;

import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Crée un compte ADMIN initial de manière idempotente en profil {@code dev}
 * uniquement lorsque {@code app.bootstrap.admin.enabled=true}.
 */
@Component
@Profile("dev")
@ConditionalOnProperty(prefix = "app.bootstrap.admin", name = "enabled", havingValue = "true")
public class DevAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevAdminInitializer.class);

    private final DevAdminProperties properties;
    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public DevAdminInitializer(
            DevAdminProperties properties,
            UserAccountRepository users,
            PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(properties.name())
                || !StringUtils.hasText(properties.email())
                || !StringUtils.hasText(properties.password())) {
            throw new IllegalStateException(
                "Configuration d'initialisation ADMIN incomplète : définissez name, email et password via variables d'environnement.");
        }

        String normalizedEmail = properties.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            log.info("Initialisation ADMIN dev ignorée : le compte existe déjà.");
            return;
        }

        UserAccount admin = new UserAccount(
            properties.name().trim(),
            normalizedEmail,
            passwordEncoder.encode(properties.password()),
            Role.ADMIN);
        users.save(admin);
        log.info("Compte ADMIN initial de développement créé.");
    }
}

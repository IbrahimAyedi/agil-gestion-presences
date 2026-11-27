package com.agil.presences.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class ApplicationConfig {

    /**
     * Horloge injectée : « aujourd'hui » (effectifs actifs) et horodatages (recordedAt, ouverture, clôture).
     * Fuseau du serveur, comme {@code today()} dans le frontend.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** BCrypt via l'encodeur délégant (préfixe {bcrypt}) : le format permet de migrer d'algorithme plus tard. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}

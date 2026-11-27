package com.agil.presences.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriétés d'initialisation du compte ADMIN en profil {@code dev} uniquement.
 * Désactivé par défaut ; les valeurs doivent être fournies par variables d'environnement.
 */
@ConfigurationProperties(prefix = "app.bootstrap.admin")
public record DevAdminProperties(boolean enabled, String name, String email, String password) {
}

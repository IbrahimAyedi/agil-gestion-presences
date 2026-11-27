package com.agil.presences.common.security;

import com.agil.presences.user.Role;

import java.util.Objects;
import java.util.UUID;

/**
 * Principal stocké dans le {@code SecurityContext} de la session HTTP.
 * Contient uniquement l'identifiant et le rôle courant (aucun mot de passe ni hash).
 */
public record AuthenticatedUser(UUID id, Role role) {

    public AuthenticatedUser {
        Objects.requireNonNull(id);
        Objects.requireNonNull(role);
    }

    public Actor toActor() {
        return new Actor(id, role);
    }
}

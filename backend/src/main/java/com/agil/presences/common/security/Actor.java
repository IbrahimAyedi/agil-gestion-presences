package com.agil.presences.common.security;

import com.agil.presences.user.Role;

import java.util.Objects;
import java.util.UUID;

/**
 * Utilisateur authentifié qui exécute une opération. Les services le reçoivent explicitement :
 * ils restent indépendants du mécanisme de session et faciles à tester.
 * La couche web le construira depuis la session à l'étape « Authentification ».
 */
public record Actor(UUID id, Role role) {

    public Actor {
        Objects.requireNonNull(id);
        Objects.requireNonNull(role);
    }

    public boolean is(Role expected) {
        return role == expected;
    }
}

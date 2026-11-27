package com.agil.presences.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** DTO pour la connexion et le jeton CSRF technique. */
public final class AuthDtos {

    public record LoginRequest(
        @NotBlank(message = "Saisissez une adresse électronique valide.")
        @Email(message = "Saisissez une adresse électronique valide.")
        @Size(max = 160, message = "Limite de 160 caractères.") String email,
        @NotBlank(message = "Saisissez le mot de passe.") String password) {
    }

    public record CsrfTokenView(String token, String headerName, String parameterName) {
    }

    private AuthDtos() {
    }
}

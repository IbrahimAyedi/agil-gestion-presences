package com.agil.presences.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** DTO des comptes. Types frontend : {@code User}, {@code UserInput} ; schémas Zod : userSchema, passwordSchema. */
public final class UserDtos {

    /** {@code User} : jamais de hash ni de secret. */
    public record UserView(UUID id, String name, String email, Role role, boolean active) {
        public static UserView from(UserAccount account) {
            return new UserView(account.getId(), account.getName(), account.getEmail(), account.getRole(), account.isActive());
        }
    }

    /**
     * Réponse de création : un {@code User} plus le mot de passe temporaire, renvoyé une seule fois et jamais stocké
     * en clair. La forme reste compatible avec {@code request<User>} du frontend (champ supplémentaire ignoré).
     */
    public record CreatedUserView(UUID id, String name, String email, Role role, boolean active, String temporaryPassword) {
        static CreatedUserView from(UserAccount account, String temporaryPassword) {
            return new CreatedUserView(account.getId(), account.getName(), account.getEmail(), account.getRole(),
                account.isActive(), temporaryPassword);
        }
    }

    public record UserCreateRequest(
        @NotBlank(message = "Saisissez au moins 2 caractères.")
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String name,
        @NotBlank(message = "Saisissez une adresse électronique valide.")
        @Email(message = "Saisissez une adresse électronique valide.")
        @Size(max = 160, message = "Limite de 160 caractères.") String email,
        @NotNull(message = "Valeur invalide.") Role role) {
    }

    /** PATCH : seuls les champs non nuls sont appliqués. */
    public record UserUpdateRequest(
        @Size(min = 2, max = 100, message = "Saisissez entre 2 et 100 caractères.") String name,
        @Email(message = "Saisissez une adresse électronique valide.")
        @Size(max = 160, message = "Limite de 160 caractères.") String email,
        Role role,
        Boolean active) {
    }

    public record PasswordChangeRequest(
        @NotBlank(message = "Saisissez le mot de passe actuel.") String current,
        @NotNull(message = "Utilisez au moins 8 caractères.")
        @Size(min = 8, max = 128, message = "Utilisez entre 8 et 128 caractères.") String next) {
    }

    private UserDtos() {
    }
}

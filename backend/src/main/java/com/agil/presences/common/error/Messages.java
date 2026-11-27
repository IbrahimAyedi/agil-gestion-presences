package com.agil.presences.common.error;

/**
 * Messages métier, repris mot pour mot de la simulation frontend (frontend/src/mocks/handlers.ts et domain.ts),
 * apostrophes typographiques comprises. Le frontend les affiche tels quels.
 * Un seul fichier facilite la comparaison avec le mock.
 */
public final class Messages {

    // Commun
    public static final String INVALID_INPUT = "Vérifiez les informations saisies.";
    public static final String ROLE_FORBIDDEN = "Cette action est réservée à un autre rôle.";

    // Comptes
    public static final String USER_NOT_FOUND = "Ce compte est introuvable.";
    public static final String EMAIL_TAKEN = "Cette adresse est déjà utilisée.";
    public static final String EMAIL_TAKEN_FIELD = "Cette adresse est déjà attribuée.";
    public static final String SELF_DEMOTION = "Vous ne pouvez pas retirer vos propres droits pendant la session.";
    public static final String TEACHER_STILL_NEEDED = "Ce compte reste nécessaire à des séances planifiées ou ouvertes.";
    public static final String WRONG_PASSWORD = "Le mot de passe actuel est incorrect.";
    public static final String WRONG_PASSWORD_FIELD = "Mot de passe incorrect.";
    public static final String SAME_PASSWORD_FIELD = "Choisissez un mot de passe différent.";

    // Classes et affectations
    public static final String CLASS_NOT_FOUND = "Cette classe est introuvable.";
    public static final String CLASS_FORBIDDEN = "Cette classe ne fait pas partie de vos affectations.";
    public static final String CLASS_ARCHIVED = "Cette classe est archivée.";
    public static final String TEACHER_UNAVAILABLE = "Choisissez un enseignant actif.";
    public static final String TEACHER_UNAVAILABLE_FIELD = "Enseignant indisponible.";
    public static final String TEACHER_SCOPE_CONFLICT =
        "Les séances planifiées ou ouvertes doivent rester dans le périmètre de leur enseignant.";

    // Étudiants et inscriptions
    public static final String STUDENT_NOT_FOUND = "Cet étudiant est introuvable.";
    public static final String REGISTRATION_TAKEN = "Ce numéro d’inscription est déjà utilisé.";
    public static final String REGISTRATION_TAKEN_FIELD = "Ce numéro est déjà attribué.";
    public static final String ENROLLMENT_INACTIVE = "La classe et l’étudiant doivent être actifs.";
    public static final String ENROLLMENT_OVERLAP = "Une inscription chevauche cette période.";
    public static final String ENROLLMENT_OVERLAP_FIELD = "Inscription existante pour cette période.";
    public static final String ENROLLMENT_NOT_FOUND = "Cette inscription est introuvable.";
    public static final String ENROLLMENT_ALREADY_ENDED = "Cette inscription se trouve déjà dans l’historique.";
    public static final String ENROLLMENT_END_BEFORE_START = "La date de fin doit suivre l’inscription.";
    public static final String ENROLLMENT_END_BEFORE_START_FIELD = "Date de fin invalide.";

    // Séances
    public static final String SESSION_NOT_FOUND = "Cette séance est introuvable.";
    public static final String SESSION_WRITER_ONLY = "Seul l’enseignant de la séance peut effectuer cette action.";
    public static final String SESSION_HOURS_FIELD = "L’heure de fin doit suivre l’heure de début.";
    public static final String SESSION_NO_ELIGIBLE = "Inscrivez au moins un étudiant admissible avant d’ouvrir cette séance.";
    public static final String SESSION_INCOMPLETE = "Enregistrez un statut pour chaque étudiant avant la clôture.";
    public static final String SESSION_BAD_TRANSITION = "Cette transition n’est pas possible dans l’état actuel.";

    // Feuille de présence
    public static final String SHEET_NOT_OPEN = "La séance doit être ouverte pour enregistrer la feuille.";
    public static final String SHEET_CHANGED = "La feuille a changé. Rechargez la version enregistrée avant de continuer.";
    public static final String SHEET_INVALID_ROWS = "La feuille comporte des étudiants en double ou non admissibles.";

    // Historique
    public static final String HISTORY_FORBIDDEN = "Cet historique est hors de votre périmètre.";

    private Messages() {
    }
}

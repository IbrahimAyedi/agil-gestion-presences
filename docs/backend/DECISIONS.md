# Décisions backend

Registre des décisions techniques et des hypothèses métier du backend. Il complète les questions ouvertes du
[registre frontend](../frontend/analysis/OPEN_BUSINESS_DECISIONS.md) (Q-01 à Q-15).
Statut : **validé** (par le développeur backend), **à coordonner** (avec la responsable du frontend) ou **proposé**.

## Décisions techniques

| ID | Décision | Statut | Justification |
| --- | --- | --- | --- |
| D-01 | Spring Boot 3.5, Java 21, Maven, PostgreSQL, Spring Data JPA, Flyway, Spring Security | validé | Pile choisie après l'audit. Java 21 et Docker disponibles sur le poste. |
| D-02 | Code dans `backend/`, branche `feature/backend` créée depuis `origin/feature/frontend` (`4cf8163`) | validé | Le backend vit à côté du frontend sans le modifier. |
| D-03 | Schéma géré uniquement par Flyway, Hibernate en `validate` | validé | Migrations versionnées et reproductibles, aucune modification implicite du schéma. |
| D-04 | Session serveur par cookie HttpOnly `AGIL_SESSION`, `SameSite=Lax` | validé | Le frontend utilise `credentials: 'include'` et ne gère aucun jeton. |
| D-05 | CSRF désactivé dans Spring Security | proposé | Le frontend n'envoie pas de jeton CSRF. Protections compensatoires : cookie `SameSite=Lax`, CORS limité aux origines configurées, écritures en JSON uniquement (pas de formulaire cross-site possible). À revoir si une autre origine est ajoutée. |
| D-06 | Format d'erreur `{ "message", "fields"? }` avec les codes 400, 401, 403, 404 et 409 | validé | Exigé par `frontend/src/lib/api.ts`. `GET /auth/session` renvoie 401 si l'utilisateur n'est pas connecté. |
| D-07 | Identifiants UUID générés par l'application et exposés en chaîne | validé | Les types frontend attendent `id: string`. |
| D-08 | Pas de suppression physique : archivage des classes, désactivation des étudiants et des comptes | validé | Le frontend ne propose aucun DELETE. L'historique des présences est préservé. |
| D-09 | La table des séances s'appelle `class_sessions` | validé | Évite la confusion avec la session HTTP. Le contrat API garde `/sessions`. |
| D-10 | Unicité garantie aussi en base : e-mail (insensible à la casse), numéro d'inscription (insensible à la casse), une présence par couple séance–étudiant | validé | Défense en profondeur face aux écritures concurrentes. Les services renvoient des 409 lisibles avant d'atteindre la contrainte. |
| D-11 | Une présence ne peut concerner qu'un étudiant de la liste figée à l'ouverture (clé étrangère vers `session_roster`) | validé | Reproduit `SessionRecord.roster` du mock (RM-04). |
| D-12 | Tests d'intégration sur PostgreSQL réel via Testcontainers (`*IT`, `mvn verify`) | validé | Même moteur qu'en dev : index fonctionnels, contraintes CHECK, Flyway. |
| D-13 | Ports configurables (`POSTGRES_PORT`, `SERVER_PORT`) | validé | Sur le poste de développement, 5432 est occupé par un PostgreSQL local et 8080 par Oracle XE. |
| D-14 | Relations JPA unidirectionnelles en chargement paresseux (`@ManyToOne(LAZY)`). Aucune collection inverse. | proposé | Pas de graphe d'objets chargé par accident. Les lectures des vues passent par `join fetch` ou `@EntityGraph`, dont le nombre de requêtes est vérifié par les tests. `default_batch_fetch_size: 50` sert de filet de sécurité. |
| D-15 | `class_teachers` et `session_roster` sont mappés en collections d'UUID (`@ElementCollection`) et non en `@ManyToMany` | proposé | Correspond exactement à `teacherIds` du contrat et à la liste figée du mock, sans charger les comptes ni les étudiants. Les clés étrangères restent garanties par la base. |
| D-16 | `class_sessions.revision` est un `@Version` JPA. L'enregistrement d'une feuille charge la séance avec `PESSIMISTIC_FORCE_INCREMENT` (`SELECT … FOR NO KEY UPDATE NOWAIT`, puis incrément immédiat). | proposé | Révision renvoyée dans la réponse, conforme au mock. Un enregistrement concurrent de la même feuille échoue immédiatement (NOWAIT) et sera traduit en 409. `OPTIMISTIC_FORCE_INCREMENT` a été écarté : il n'incrémente qu'au commit (prouvé par test). |
| D-17 | Entités jamais exposées par l'API : des DTO dédiés seront créés à l'étape des services et contrôleurs. Les collections sont exposées en lecture seule (`Set.copyOf`). | validé | Exigence de l'étape 2. Évite les fuites (`password_hash`) et le couplage au schéma. |
| D-18 | Entité `UserAccount` (table `users`) | validé | Évite la confusion avec `User` de Spring Security. |

## Hypothèses métier

| Question | Règle retenue | Statut |
| --- | --- | --- |
| Q-01 Retards | `RETARD` est une catégorie distincte, comptée ni comme présence ni comme absence. `attendanceRate = present / observations`, `absenceRate = absent / observations`. | validé (identique au mock) |
| Q-02 Absences justifiées | Hors MVP. Le champ `justified` reste dans le contrat et vaut toujours `false`. Aucun endpoint de saisie. | validé |
| Q-07 Séances annulées | Hors MVP. Trois états : `PLANIFIEE`, `OUVERTE`, `CLOTUREE`. | validé |
| Q-11 Création de comptes | Mot de passe temporaire aléatoire et sûr, renvoyé une seule fois à l'administrateur. Seul un hash BCrypt est stocké. | validé. La forme de la réponse est à coordonner (le type `User` ne prévoit pas ce champ). |
| Q-03, Q-04, Q-06, Q-09 | Reprendre le comportement du mock : séances clôturées uniquement, liste figée, taux `null` sans observation, seuil de risque inclusif de 20 % (configurable), aucune correction après clôture, sauvegarde partielle permise mais clôture bloquée si une ligne est incomplète. | proposé, à confirmer avant l'étape des statistiques |

## Adaptations frontend identifiées (non réalisées)

Cinq fichiers masquent des fonctions en mode API (`demoMode`) : `app/router.tsx`, `app/Layout.tsx` (page Utilisateurs), `features/classes/ClassEditor.tsx` (affectation d'un enseignant, indispensable au parcours enseignant), `features/account/ProfileDialog.tsx` (mot de passe) et `features/statistics/Dashboard.tsx` (indicateur Comptes).
Statut : **à coordonner** avec la responsable du frontend, après mise à disposition des endpoints correspondants.

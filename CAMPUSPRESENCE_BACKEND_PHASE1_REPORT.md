# CAMPUSPRÉSENCE — RAPPORT D’IMPLÉMENTATION BACKEND PHASE 1 (BACK-01 À BACK-05)

**Date :** 27 novembre 2026  
**Branche locale :** `work/backend-phase1`  
**Commit de référence (HEAD) :** `955f19e208a4f205ced22d999c4bcf2720a075d2` (`feat(backend): add Spring Boot backend foundation`)  
**Périmètre :** `BACK-01` à `BACK-05` (11 opérations REST métier sur 23 + 1 endpoint technique CSRF)

---

## 1. Résumé exécutif

- **Objectif :** Implémenter la première moitié du backlog Backend restant (`BACK-01` à `BACK-05`) en réutilisant strictement la fondation existante (entités JPA, DTOs, repositories, `AccessPolicy`, `Messages`, `BusinessException`, `SecurityConfig`), sans modifier le Frontend ni la migration Flyway V1.
- **Périmètre réel réalisé :**
  - `BACK-01` : Gestionnaire global des exceptions REST (`GlobalExceptionHandler`) conforme au contrat `ApiError`.
  - `BACK-02` : Authentification, session HTTP (`AGIL_SESSION`), synchronisation active du compte à chaque requête (`ActiveUserSessionFilter`), changement de mot de passe et protection CSRF SPA (`GET /auth/csrf`, cookie `XSRF-TOKEN`, en-tête `X-XSRF-TOKEN`).
  - `BACK-03` : Initialisation idempotente et optionnelle d’un compte `ADMIN` en profil `dev` uniquement (`DevAdminProperties`, `DevAdminInitializer`), désactivée par défaut et sans secret codé en dur.
  - `BACK-04` : Gestion des utilisateurs et des rôles (`GET /users`, `POST /users`, `PATCH /users/{id}`) avec génération sécurisée de mot de passe temporaire (`CreatedUserView`) et en-tête `Cache-Control: no-store`.
  - `BACK-05` : Gestion des classes et affectation des enseignants (`GET /classes`, `POST /classes`, `GET /classes/{id}`, `PATCH /classes/{id}`) avec contrôle de périmètre serveur et protection contre les états incohérents.
- **Verdict :** **`PARTIAL`** — Les 11 opérations REST métier (et l’endpoint technique CSRF) sont implémentées, compilées sous Java 21 et vérifiées par **29/29** tests unitaires et MockMvc (`PASS`). Toutefois, les tests d’intégration PostgreSQL (`*IT` via Testcontainers) sont **`BLOCKED`** en raison de l’indisponibilité de Docker dans l’environnement d’exécution, et plusieurs règles provisoires (`D-05`, `Q-08`, `Q-11`, `Q-12`) restent à valider conjointement avec le binôme.

---

## 2. État initial

- **Branche :** `work/backend-phase1` (vérifiée avant toute écriture).
- **Commit HEAD :** `955f19e` (`feat(backend): add Spring Boot backend foundation`).
- **Environnement :**
  - OS : Windows.
  - Java par défaut dans le `PATH` : Java 17.0.20.1 (`java -version`).
  - Java 21.0.12 disponible dans `C:\Program Files\Java\jdk-21.0.12` (configuré localement dans le processus PowerShell pour Maven).
  - Docker : absent du `PATH` Windows ; `wsl -l -q` bloqué (`Wsl/E_ACCESSDENIED`).
  - Ports `5173`, `5174`, `5432`, `8080` : aucun service actif détecté lors du preflight.
- **État du Backend avant intervention :**
  - 35 fichiers Java principaux (entités JPA, DTOs, repositories, `SecurityConfig`, `AccessPolicy`, `ApiError`, `BusinessException`, `Messages`) et 11 fichiers de test (`ApiErrorTest` + 10 classes `*IT` / fixtures).
  - 0 `@RestController`, 0 `@Service`, 0 `@RestControllerAdvice`, 0 mécanisme d’initialisation `ADMIN`.

---

## 3. Outils utilisés

- **Outils exécutés :**
  - `git` (lecture seule : `status`, `rev-parse`, `log`, `diff`) pour vérifier la branche, l’intégrité du Frontend et l’inventaire des modifications.
  - Maven Wrapper (`backend/mvnw.cmd`, Maven 3.9.16) avec JDK 21.0.12 pour compiler et exécuter Surefire.
  - JUnit 5, Mockito et Spring Security Test (`MockMvc`) pour les tests unitaires et Web.
  - Agent ByteBuddy (`-javaagent:D:\dev\outils\Maven\depot_local\net\bytebuddy\byte-buddy-agent\1.17.8\byte-buddy-agent-1.17.8.jar`) passé via `-DargLine` à Surefire : l’auto-attachement dynamique de Mockito restait bloqué dans le sandbox Windows ; l’agent explicite permet l’exécution normale des tests.
- **Outils indisponibles :**
  - Docker / Testcontainers (`BLOCKED`, `wsl` inaccessible).
- **Dépendances ajoutées :** Aucune modification de `backend/pom.xml`.

---

## 4. Plan exécuté

1. **Preflight (Phase 0)** — Vérification branche, commit, ports, Java 21, Docker, fichiers de référence : `DONE`.
2. **BACK-01** — `GlobalExceptionHandler` + `GlobalExceptionHandlerTest` : `DONE` (unitaire).
3. **BACK-02** — `AuthenticatedUser`, `ActiveUserSessionFilter`, `ActorArgumentResolver`, `WebMvcConfig`, `SecurityConfig`, `AuthDtos`, `AuthService`, `AuthController` + `AuthControllerWebTest` : `DONE` (MockMvc).
4. **BACK-03** — `DevAdminProperties`, `DevAdminInitializer` + `DevAdminInitializerTest` : `DONE` (unitaire).
5. **BACK-04** — `UserAccountRepository` (`countByRoleAndActiveTrue`), `UserService`, `UserController` + `UserServiceTest` + `UserAndClassControllersWebTest` : `DONE` (unitaire + MockMvc).
6. **BACK-05** — `ClassGroupService`, `ClassGroupController` + `ClassGroupServiceTest` + `UserAndClassControllersWebTest` : `DONE` (unitaire + MockMvc).
7. **Niveau 3 PostgreSQL (`mvnw verify`)** — `BLOCKED` (Docker indisponible).
8. **Revue finale et rapport** — `DONE`.

---

## 5. BACK-01 — Gestion globale des erreurs REST

- **Classe créée :** `backend/src/main/java/com/agil/presences/common/web/GlobalExceptionHandler.java` (`@RestControllerAdvice`).
- **Erreurs traitées :**
  - `BusinessException` -> statut `ex.type().httpStatus()` (`400`, `403`, `404`, `409`) et corps `ApiError(message, fields)`.
  - `MethodArgumentNotValidException` -> HTTP `400`, `Messages.INVALID_INPUT`, `fields` rempli par le premier message de chaque champ invalide.
  - `HttpMessageNotReadableException` et `MethodArgumentTypeMismatchException` (ex. UUID invalide) -> HTTP `400`, `Messages.INVALID_INPUT`.
  - `ObjectOptimisticLockingFailureException`, `PessimisticLockingFailureException`, `CannotAcquireLockException` -> HTTP `409`, `Messages.SHEET_CHANGED`.
  - `DataIntegrityViolationException` -> traduction ciblée uniquement pour les contraintes connues (`uk_users_email`, `uk_students_registration`, `uk_attendance_session_student`) en HTTP `409` ; toute autre erreur SQL renvoie HTTP `500` avec message générique sans fuite SQL.
  - `AuthenticationException` -> HTTP `401` (`BadCredentialsException` conserve son message sûr ; les autres renvoient le message générique de session expirée).
  - `AccessDeniedException` -> HTTP `403`.
  - `Exception` -> HTTP `500` générique (`"Une erreur interne est survenue."`), sans stack trace ni donnée sensible.
- **Tests et preuves :**
  - `ApiErrorTest` : 2/2 `PASS`.
  - `GlobalExceptionHandlerTest` : 6/6 `PASS`.

---

## 6. BACK-02 — Authentification, session HTTP et CSRF

- **Architecture d’authentification :**
  - `AuthDtos` (`LoginRequest`, `CsrfTokenView`).
  - `AuthService` : vérification par e-mail insensible à la casse (`findByEmailIgnoreCase`), contrôle `account.isActive()` et `passwordEncoder.matches(...)`, erreur générique `401` `"Adresse ou mot de passe incorrect."` sans révéler l’existence ni l’état du compte.
  - `AuthController` : `GET /auth/csrf`, `POST /auth/login`, `GET /auth/session`, `POST /auth/logout`, `PUT /auth/password`.
  - `AuthenticatedUser` + `ActorArgumentResolver` + `WebMvcConfig` : résolution propre de `Actor` dans les contrôleurs.
- **Gestion des sessions :**
  - Cookie `AGIL_SESSION` conservé (`HttpOnly`, `SameSite=Lax`, timeout `8h`, `application.yml`).
  - Protection contre la fixation de session : `request.getSession(true); request.changeSessionId();` lors du login et `request.changeSessionId()` lors du changement de mot de passe.
  - Persistance explicite du `SecurityContext` via `HttpSessionSecurityContextRepository`.
  - `ActiveUserSessionFilter` : synchronise à chaque requête le principal avec `UserAccountRepository` ; toute désactivation de compte invalide immédiatement la session (`401`), et tout changement de rôle met à jour les autorités sans droits obsolètes.
  - `POST /auth/logout` : invalide la `HttpSession`, nettoie `SecurityContextHolder`, expire le cookie `AGIL_SESSION` (`Max-Age=0`), renouvelle le jeton CSRF et renvoie `204`.
- **Sécurité et CSRF (décision provisoire D-05) :**
  - Activation de la protection CSRF avec `CookieCsrfTokenRepository.withHttpOnlyFalse()` (`cookiePath = "/"`, cookie `XSRF-TOKEN`, en-tête `X-XSRF-TOKEN`) et `CsrfTokenRequestAttributeHandler`.
  - Endpoint technique `GET /auth/csrf` (hors compteur des 11 opérations métier) qui émet le cookie `XSRF-TOKEN` et renvoie `CsrfTokenView(token, headerName, parameterName)`.
  - Renouvellement du jeton CSRF lors de `POST /auth/login` et `POST /auth/logout`.
  - CORS étendu pour autoriser l’en-tête `X-XSRF-TOKEN`.
- **Tests et preuves :**
  - `AuthControllerWebTest` : 7/7 `PASS` (CSRF cookie/JSON, blocage `403` sans CSRF, login valide, login invalide `401`, compte désactivé `401`, session active/absente, logout + réutilisation impossible de l’ancienne session, invalidation immédiate après désactivation, changement de mot de passe + BCrypt + validations, pré-vol CORS, absence de `passwordHash`).

---

## 7. BACK-03 — Initialisation ADMIN en développement

- **Mécanisme :**
  - `DevAdminProperties` (`@ConfigurationProperties(prefix = "app.bootstrap.admin")`) : `enabled`, `name`, `email`, `password`.
  - `DevAdminInitializer` (`ApplicationRunner`) annoté `@Profile("dev")` et `@ConditionalOnProperty(prefix = "app.bootstrap.admin", name = "enabled", havingValue = "true")`.
- **Garanties :**
  - Désactivé par défaut (`matchIfMissing = false`).
  - Aucun mot de passe ni e-mail par défaut dans le code ou les fichiers YAML.
  - Rejette toute configuration incomplète (`IllegalStateException`).
  - Idempotent : si `users.existsByEmailIgnoreCase(normalizedEmail)` est vrai, aucune création, aucune modification et aucune réinitialisation de mot de passe.
  - Hash BCrypt via `PasswordEncoder` avant persistance ; aucun mot de passe journalisé.
- **Tests et preuves :**
  - `DevAdminInitializerTest` : 4/4 `PASS` (annotations `@Profile("dev")` et `@ConditionalOnProperty`, création avec hash `{bcrypt}`, idempotence, rejet si propriété manquante).
  - Non exécuté contre la base locale persistante `agil_presences`.

---

## 8. BACK-04 — Gestion des utilisateurs et des rôles

- **Composants :** `UserService`, `UserController`, ajout de `countByRoleAndActiveTrue(Role)` dans `UserAccountRepository`.
- **Règles et sécurité :**
  - Accès réservé à `ADMIN` via `AccessPolicy.requireRole(actor, Role.ADMIN)` (`403` pour `ENSEIGNANT`/`RESPONSABLE`, `401` anonyme).
  - Normalisation de l’e-mail (`trim().toLowerCase(Locale.ROOT)`) et unicité insensible à la casse (`409` `Messages.EMAIL_TAKEN`).
  - Génération d’un mot de passe temporaire de 16 caractères via `SecureRandom`, hashé par BCrypt, renvoyé une seule fois dans `CreatedUserView` (`201 Created`) avec `Cache-Control: no-store` et `Pragma: no-cache`.
  - Sémantique `PATCH` : seuls les champs non nuls sont modifiés ; aucune suppression physique.
  - Protections : interdiction de l’auto-désactivation / auto-rétrogradation (`Messages.SELF_DEMOTION`), protection du dernier `ADMIN` actif (`LAST_ADMIN_PROTECTED`), blocage de désactivation/changement de rôle d’un enseignant ayant des séances non clôturées (`Messages.TEACHER_STILL_NEEDED`).
- **Tests et preuves :**
  - `UserServiceTest` : 4/4 `PASS`.
  - `UserAndClassControllersWebTest` : couvert (liste, création `201` + `no-store`, validation `400`, PATCH `200`, contrôle `401`/`403`, absence de `passwordHash`).

---

## 9. BACK-05 — Gestion des classes et affectation des enseignants

- **Composants :** `ClassGroupService`, `ClassGroupController`.
- **Règles et périmètre :**
  - `GET /classes` et `GET /classes/{id}` : autorisés pour `ADMIN` et `ENSEIGNANT` (`RESPONSABLE` reçoit `403`, anonyme `401`). `ENSEIGNANT` ne voit que ses classes affectées (`AccessPolicy.visibleClasses` / `AccessPolicy.requireClass`).
  - `POST /classes` et `PATCH /classes/{id}` : réservés à `ADMIN` (`403` sinon).
  - Affectations (`teacherIds`) : vérification que chaque enseignant ajouté existe, possède le rôle `ENSEIGNANT` et est actif (`findByIdInAndRoleAndActiveTrue`), sinon `400` sur `teacherId` (`Messages.TEACHER_UNAVAILABLE`).
  - Protection des séances non clôturées : impossible de désaffecter un enseignant ayant des séances `PLANIFIEE` ou `OUVERTE` (`409` `Messages.TEACHER_SCOPE_CONFLICT`).
  - Archivage (`PATCH` `archived=true`) : aucune suppression physique ; refus `409` si la classe possède des séances non clôturées (règle conservatrice provisoire pour `Q-12`).
  - Lectures optimisées : comptage groupé des inscriptions actives (`countActiveStudents`), `findByClassIdWithStudent` et `findByClassIdWithDetails` sans N+1.
- **Tests et preuves :**
  - `ClassGroupServiceTest` : 4/4 `PASS`.
  - `UserAndClassControllersWebTest` : couvert (`401`, `403`, `200`, `201`, `ClassGroupView`, `ClassDetailView`).

---

## 10. Matrice des endpoints (11 opérations métier + 1 technique)

| Méthode | URL | Controller | Service | DTO | Autorisations | Tests | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `GET` | `/auth/csrf` *(technique)* | `AuthController` | — | `CsrfTokenView` | Public | MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `POST` | `/auth/login` | `AuthController` | `AuthService` | `LoginRequest` -> `UserView` | Public + CSRF | MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `GET` | `/auth/session` | `AuthController` | `AuthService` | `UserView` | Authentifié | MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `POST` | `/auth/logout` | `AuthController` | — | `204 No Content` | Public + CSRF | MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `PUT` | `/auth/password` | `AuthController` | `AuthService` | `PasswordChangeRequest` -> `204` | Authentifié + CSRF | MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `GET` | `/users` | `UserController` | `UserService` | `List<UserView>` | `ADMIN` | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `POST` | `/users` | `UserController` | `UserService` | `UserCreateRequest` -> `CreatedUserView` | `ADMIN` + CSRF | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `PATCH` | `/users/{id}` | `UserController` | `UserService` | `UserUpdateRequest` -> `UserView` | `ADMIN` + CSRF | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `GET` | `/classes` | `ClassGroupController` | `ClassGroupService` | `List<ClassGroupView>` | `ADMIN`, `ENSEIGNANT` | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `POST` | `/classes` | `ClassGroupController` | `ClassGroupService` | `ClassCreateRequest` -> `ClassGroupView` | `ADMIN` + CSRF | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `GET` | `/classes/{id}` | `ClassGroupController` | `ClassGroupService` | `ClassDetailView` | `ADMIN`, `ENSEIGNANT` (affecté) | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |
| `PATCH` | `/classes/{id}` | `ClassGroupController` | `ClassGroupService` | `ClassUpdateRequest` -> `ClassGroupView` | `ADMIN` + CSRF | Unit + MockMvc (`PASS`) | Implémenté & vérifié (MockMvc) |

---

## 11. Base de données

- **Schéma utilisé :** Flyway `V1__init_schema.sql` conservé intact (`ddl-auto: validate`).
- **Migrations ajoutées :** Aucune.
- **Contraintes exploitées :** `uk_users_email`, `ck_users_role`, `class_teachers` (`fk_class_teachers_teacher`), `class_sessions` (`status`).
- **Tests PostgreSQL (`*IT`) :** `BLOCKED` (Docker indisponible dans l’environnement Windows/WSL).
- **Préservation de la base persistante :** Confirmée — aucune commande `psql`, aucune migration, aucune écriture ni démarrage contre `agil_presences` (`127.0.0.1:5432`) n’a été exécutée.

---

## 12. Sécurité

- **Protections implémentées :**
  - Authentification par session serveur `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`, `8h`), rotation d’ID de session au login et changement de mot de passe.
  - Hachage BCrypt (`PasswordEncoderFactories.createDelegatingPasswordEncoder()`), jamais de `passwordHash` dans les DTOs ni de mot de passe dans les logs.
  - Synchronisation en base à chaque requête (`ActiveUserSessionFilter`) : révocation immédiate des comptes désactivés et mise à jour immédiate des rôles modifiés.
  - Protection CSRF SPA (`CookieCsrfTokenRepository.withHttpOnlyFalse()`, cookie `XSRF-TOKEN`, en-tête `X-XSRF-TOKEN`) sur toutes les requêtes modifiant l’état, y compris `/auth/login`, `/auth/logout`, `/auth/password`.
  - CORS restreint à `app.cors.allowed-origins` avec `allowCredentials = true` et en-tête `X-XSRF-TOKEN` autorisé.
  - Contrôles d’accès serveur systématiques (`AccessPolicy`).
- **Risques restants :**
  - Les flux réels avec PostgreSQL (contraintes SQL uniques concurrentes, `PESSIMISTIC_WRITE` sur `findByIdForUpdate`, persistance réelle de session et `DevAdminInitializer` au démarrage Spring Boot) n’ont pas pu être testés en intégration (`BLOCKED` par Docker).
  - Le Frontend actuel n’envoie pas encore l’en-tête `X-XSRF-TOKEN` (`FRONT-01`..`FRONT-03` hors périmètre).

---

## 13. Résultats des tests

- **Commande exécutée (sous Java 21.0.12 depuis `backend/`) :**
  ```powershell
  .\mvnw.cmd test '-DargLine=-javaagent:D:\dev\outils\Maven\depot_local\net\bytebuddy\byte-buddy-agent\1.17.8\byte-buddy-agent-1.17.8.jar'
  ```
- **Résultats Surefire observés :**
  - `AuthControllerWebTest` : 7 exécutés, 7 réussis, 0 échec, 0 erreur, 0 ignoré.
  - `ClassGroupServiceTest` : 4 exécutés, 4 réussis, 0 échec, 0 erreur, 0 ignoré.
  - `ApiErrorTest` : 2 exécutés, 2 réussis, 0 échec, 0 erreur, 0 ignoré.
  - `GlobalExceptionHandlerTest` : 6 exécutés, 6 réussis, 0 échec, 0 erreur, 0 ignoré.
  - `DevAdminInitializerTest` : 4 exécutés, 4 réussis, 0 échec, 0 erreur, 0 ignoré.
  - `UserServiceTest` : 4 exécutés, 4 réussis, 0 échec, 0 erreur, 0 ignoré.
  - `UserAndClassControllersWebTest` : 2 exécutés, 2 réussis, 0 échec, 0 erreur, 0 ignoré.
  - **Total Unit + MockMvc :** **29 exécutés, 29 réussis, 0 échec, 0 erreur, 0 ignoré (`PASS`)**.
- **Tests d’intégration PostgreSQL (`*IT` via `mvnw verify`) :** **`BLOCKED`** (Docker indisponible). Les 10 fichiers `*IT` / fixtures existants restent intacts et non exécutés.

---

## 14. Compatibilité Frontend

- **Contrats compatibles :**
  - `LoginRequest`, `UserView`, `PasswordChangeRequest`, `ClassGroupView`, `ClassDetailView`, `ClassCreateRequest`, `ClassUpdateRequest`, `ApiError` correspondent aux types de `frontend/src/lib/types.ts` et `frontend/src/lib/api.ts`.
- **Écarts et adaptations futures (`FRONT-01`..`FRONT-03`, non implémentées) :**
  1. **CSRF (`D-05`) :** Le Frontend devra appeler `GET /auth/csrf` (ou lire le cookie `XSRF-TOKEN`) et transmettre l’en-tête `X-XSRF-TOKEN` sur `POST`, `PUT`, `PATCH`, `DELETE` (y compris `/auth/login` et `/auth/logout`).
  2. **`CreatedUserView.temporaryPassword` (`Q-11`) :** `POST /users` renvoie un champ supplémentaire `temporaryPassword` que `UsersPage.tsx` devra afficher une seule fois à l’administrateur.
  3. **Levers `demoMode` :** `router.tsx`, `Layout.tsx`, `ClassEditor.tsx`, `ProfileDialog.tsx`, `Dashboard.tsx` masquent encore des fonctionnalités lorsque `demoMode === false`.
- **Absence de modifications Frontend :** Confirmée (`git diff -- frontend/` vide, aucun fichier ajouté dans `frontend/`).

---

## 15. Inventaire des fichiers

- **Fichiers modifiés (2) :**
  - `backend/src/main/java/com/agil/presences/config/SecurityConfig.java` (activation CSRF SPA, `ActiveUserSessionFilter`, `SecurityContextRepository`, ouverture `/auth/csrf`, `/auth/login`, `/auth/logout`, CORS `X-XSRF-TOKEN`).
  - `backend/src/main/java/com/agil/presences/user/UserAccountRepository.java` (ajout de `countByRoleAndActiveTrue(Role)` pour protéger le dernier `ADMIN` actif).
- **Fichiers créés — code principal (14) :**
  - `backend/src/main/java/com/agil/presences/common/web/GlobalExceptionHandler.java`
  - `backend/src/main/java/com/agil/presences/common/security/AuthenticatedUser.java`
  - `backend/src/main/java/com/agil/presences/common/security/ActiveUserSessionFilter.java`
  - `backend/src/main/java/com/agil/presences/common/security/ActorArgumentResolver.java`
  - `backend/src/main/java/com/agil/presences/config/WebMvcConfig.java`
  - `backend/src/main/java/com/agil/presences/config/DevAdminProperties.java`
  - `backend/src/main/java/com/agil/presences/config/DevAdminInitializer.java`
  - `backend/src/main/java/com/agil/presences/auth/AuthDtos.java`
  - `backend/src/main/java/com/agil/presences/auth/AuthService.java`
  - `backend/src/main/java/com/agil/presences/auth/AuthController.java`
  - `backend/src/main/java/com/agil/presences/user/UserService.java`
  - `backend/src/main/java/com/agil/presences/user/UserController.java`
  - `backend/src/main/java/com/agil/presences/classgroup/ClassGroupService.java`
  - `backend/src/main/java/com/agil/presences/classgroup/ClassGroupController.java`
- **Fichiers créés — tests (6) :**
  - `backend/src/test/java/com/agil/presences/common/web/GlobalExceptionHandlerTest.java`
  - `backend/src/test/java/com/agil/presences/config/DevAdminInitializerTest.java`
  - `backend/src/test/java/com/agil/presences/user/UserServiceTest.java`
  - `backend/src/test/java/com/agil/presences/classgroup/ClassGroupServiceTest.java`
  - `backend/src/test/java/com/agil/presences/auth/AuthControllerWebTest.java`
  - `backend/src/test/java/com/agil/presences/web/UserAndClassControllersWebTest.java`
- **Rapport créé (1) :**
  - `CAMPUSPRESENCE_BACKEND_PHASE1_REPORT.md`
- **Fichiers supprimés :** 0.

---

## 16. Décisions métier et techniques

- **Conservées :** `D-01` à `D-04`, `D-06` à `D-18` (session cookie `AGIL_SESSION`, format `ApiError`, UUID, absence de `DELETE` physique, `ddl-auto: validate`).
- **Provisoires appliquées (validation conjointe requise) :**
  - **D-05 (CSRF) :** Activation de la protection CSRF SPA (`XSRF-TOKEN` + `X-XSRF-TOKEN` + `GET /auth/csrf`) en remplacement provisoire de la désactivation proposée initialement, afin de sécuriser les mutations avec session cookie. À coordonner avec la responsable Frontend.
  - **Q-08 (périmètre enseignant) :** Un `ENSEIGNANT` ne consulte que ses classes affectées (`403` sinon) ; `RESPONSABLE` reçoit `403` sur `/classes` et `/users`.
  - **Q-11 (comptes et profil) :** Création par `ADMIN` uniquement avec mot de passe temporaire aléatoire renvoyé une fois (`CreatedUserView`) ; protection du dernier `ADMIN` actif.
  - **Q-12 (archivage et désactivation) :** Pas de suppression physique ; blocage `409` si l’archivage d’une classe ou la désactivation/rétrogradation d’un enseignant entre en conflit avec des séances `PLANIFIEE` ou `OUVERTE`.

---

## 17. Backlog mis à jour (constat sans modification des fichiers sources)

| Tâche | Périmètre | Statut |
| --- | --- | --- |
| `BACK-01` | Gestion globale des erreurs REST | `DONE` (unitaires) / `NOT_VERIFIED` (PostgreSQL `*IT`) |
| `BACK-02` | Authentification, session HTTP et CSRF | `DONE` (MockMvc) / `BLOCKED` (PostgreSQL `*IT`) |
| `BACK-03` | Initialisation ADMIN en dev | `DONE` (unitaires) / `NOT_TESTED` (démarrage `dev` réel) |
| `BACK-04` | Gestion des utilisateurs et rôles | `DONE` (unitaires + MockMvc) / `BLOCKED` (PostgreSQL `*IT`) |
| `BACK-05` | Gestion des classes et affectations | `DONE` (unitaires + MockMvc) / `BLOCKED` (PostgreSQL `*IT`) |
| `BACK-06` | Gestion des étudiants | `TO DO` (hors périmètre Phase 1) |
| `BACK-07` | Gestion des inscriptions | `TO DO` (hors périmètre Phase 1) |
| `BACK-08` | Gestion des séances | `TO DO` (hors périmètre Phase 1) |
| `BACK-09` | Feuilles de présence et concurrence | `TO DO` (hors périmètre Phase 1) |
| `BACK-10` | Historique et statistiques | `TO DO` (hors périmètre Phase 1) |

---

## 18. Travail restant — Phase 2 (`BACK-06` à `BACK-10`)

- `BACK-06` (`/students`, `/students/{id}`) : réutiliser `Student`, `StudentDtos`, `StudentRepository`, unicité `uk_students_registration`.
- `BACK-07` (`/classes/{id}/enrollments`, `/classes/{id}/enrollments/{enrollmentId}`) : réutiliser `ClassGroupRepository.findByIdForUpdate`, `EnrollmentRepository.existsOverlapping`.
- `BACK-08` (`/classes/{id}/sessions`, `/sessions/{id}`, `/sessions/{id}/transition`) : réutiliser `ClassSessionRepository.findByIdForUpdate`, `EnrollmentRepository.findEligibleStudentIds`.
- `BACK-09` (`/sessions/{id}/attendance`) : réutiliser `findByIdForAttendanceUpdate` (`PESSIMISTIC_FORCE_INCREMENT`) et `AttendanceRecordRepository`.
- `BACK-10` (`/students/{id}/history`, `/statistics`) : réutiliser `AttendanceCounts`, `StatisticsProperties` (`absence-threshold: 20`) et valider `Q-01`..`Q-09`.

---

## 19. Commandes de reproduction

```powershell
# 1. Activer Java 21 dans le processus PowerShell courant
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# 2. Compiler
Set-Location D:\AGIL\agil-gestion-presences\backend
.\mvnw.cmd clean compile

# 3. Exécuter les tests unitaires et MockMvc (avec agent ByteBuddy)
.\mvnw.cmd test '-DargLine=-javaagent:D:\dev\outils\Maven\depot_local\net\bytebuddy\byte-buddy-agent\1.17.8\byte-buddy-agent-1.17.8.jar'

# 4. Exécuter les tests d'intégration PostgreSQL (lorsque Docker sera disponible)
.\mvnw.cmd verify

# 5. Configurer l'initialisation ADMIN en dev (sans secret versionné) et démarrer après autorisation
$env:APP_BOOTSTRAP_ADMIN_ENABLED = 'true'
$env:APP_BOOTSTRAP_ADMIN_NAME = 'Admin CampusPresence'
$env:APP_BOOTSTRAP_ADMIN_EMAIL = 'admin@campus.example'
$env:APP_BOOTSTRAP_ADMIN_PASSWORD = '<mot-de-passe-temporaire-fourni-localement>'
.\mvnw.cmd spring-boot:run

# 6. Vérifier Actuator Health (une fois le serveur démarré)
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
```

---

## 20. Verdict final

- **Verdict :** **`PARTIAL`**
- **Justification :** Les 5 tâches (`BACK-01` à `BACK-05`) et les 11 opérations REST métier (plus `GET /auth/csrf`) sont implémentées, compilent proprement sous Java 21 et réussissent l’ensemble des **29** tests unitaires et MockMvc (`PASS`). Le verdict reste `PARTIAL` car les tests d’intégration réels PostgreSQL (`*IT` / Testcontainers) sont **`BLOCKED`** par l’absence de Docker dans l’environnement, et les décisions provisoires (`D-05`, `Q-08`, `Q-11`, `Q-12`) nécessitent une validation conjointe avant intégration Frontend/Backend.
- **Recommandation pour la suite :** Exécuter `.\mvnw.cmd verify` dans un environnement disposant de Docker, valider conjointement le contrat CSRF (`D-05`) et `CreatedUserView` (`Q-11`) avec le responsable Frontend, puis autoriser la Phase 2 (`BACK-06` à `BACK-10`).

# CAMPUSPRÉSENCE — QUALITY GATE PHASE 1 (BACK-01 À BACK-05)

**Date :** 27 novembre 2026  
**Branche :** `work/backend-phase1`  
**Commit de référence (HEAD) :** `955f19e208a4f205ced22d999c4bcf2720a075d2`  
**Périmètre :** Revue ciblée, corrections et tests complémentaires de `BACK-01` à `BACK-05` (11 opérations REST métier + `GET /auth/csrf`)

---

## 1. Revue Phase 1 et anomalies démontrées

### BACK-01 — Gestion globale des erreurs (`GlobalExceptionHandler`)
- **Constat :** `GlobalExceptionHandler` gère `BusinessException` (`400`, `403`, `404`, `409`), `MethodArgumentNotValidException` (`400`, `fields`), `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, les conflits de verrouillage (`409`), `DataIntegrityViolationException` (mappage ciblé sur `uk_users_email`, `uk_students_registration`, `uk_attendance_session_student`, `500` générique sinon), `AuthenticationException` (`401`), `AccessDeniedException` (`403`) et `Exception` (`500` générique).
- **Anomalie :** Aucune anomalie bloquante démontrée.

### BACK-02 — Authentification, session HTTP et CSRF
- **Constat :**
  - Authentification BCrypt via `UserAccountRepository.findByEmailIgnoreCase` et `PasswordEncoder`.
  - Session HTTP `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`, `8h`), rotation d'identifiant au login et au changement de mot de passe (`changeSessionId()`).
  - `ActiveUserSessionFilter` resynchronise le principal à chaque requête (révocation immédiate si `active=false`, mise à jour immédiate du rôle).
  - `POST /auth/logout` invalide la session, expire le cookie `AGIL_SESSION` (`Max-Age=0`) et renouvelle le jeton CSRF.
- **Anomalies démontrées et corrigées :**
  1. **Compte Spring Security auto-généré (`UserDetailsServiceAutoConfiguration`) :** Les logs de démarrage affichaient `Using generated security password: ...` car aucun bean `AuthenticationManager` ni `UserDetailsService` n'était déclaré. Bien que `httpBasic` et `formLogin` soient désactivés, un bean `AuthenticationManager` explicite refusant toute authentification directe a été ajouté dans `SecurityConfig` afin de désactiver proprement `UserDetailsServiceAutoConfiguration`.
  2. **Javadoc obsolète dans `SecurityConfig` :** Le commentaire indiquait encore « CSRF : désactivé », alors que la protection CSRF SPA (`CookieCsrfTokenRepository.withHttpOnlyFalse()`) est active. Commentaire mis à jour.
  3. **Test CSRF réel sans helper MockMvc :** `AuthControllerWebTest` ne testait les mutations qu'avec `.with(csrf())`. Un test dédié (`RealCsrfFlowWebTest`) a été ajouté pour valider le flux réel `GET /auth/csrf` -> cookie `XSRF-TOKEN` + en-tête `X-XSRF-TOKEN` sur `POST /auth/login`.
- **Politique d'invalidation des autres sessions après changement de mot de passe :**
  - `PUT /auth/password` appelle `request.changeSessionId()` sur la session courante. Avec des sessions Servlet standard en mémoire (`HttpSession` sans Spring Session centralisé), les autres navigateurs éventuellement connectés conservent leur session jusqu'à expiration ou déconnexion. Cette limite est documentée.

### BACK-03 — Bootstrap ADMIN (`DevAdminProperties`, `DevAdminInitializer`)
- **Constat :** Annoté `@Profile("dev")` et `@ConditionalOnProperty(prefix = "app.bootstrap.admin", name = "enabled", havingValue = "true")`, désactivé par défaut, sans valeur par défaut pour l'e-mail ou le mot de passe, idempotent (`existsByEmailIgnoreCase`) et hashé via BCrypt.
- **Anomalie :** Aucune. Non exécuté contre la base locale persistante `agil_presences`.

### BACK-04 — Utilisateurs (`UserService`, `UserController`, `UserAccountRepository`)
- **Constat :** Accès `ADMIN` uniquement, normalisation e-mail, mot de passe temporaire aléatoire de 16 caractères renvoyé une seule fois avec `Cache-Control: no-store`, protection contre l'auto-désactivation/rétrogradation et contre la désactivation d'un enseignant ayant des séances non clôturées.
- **Anomalie démontrée et corrigée :**
  - **Protection du dernier `ADMIN` actif sous concurrence :** `UserService.updateUser` utilisait `users.countByRoleAndActiveTrue(Role.ADMIN)` sans verrouillage de ligne, exposant deux requêtes concurrentes à désactiver simultanément les deux derniers administrateurs. Ajout de `UserAccountRepository.findByRoleAndActiveTrueForUpdate(Role)` avec `@Lock(LockModeType.PESSIMISTIC_WRITE)` et utilisation dans `UserService.updateUser`.

### BACK-05 — Classes (`ClassGroupService`, `ClassGroupController`)
- **Constat :** `GET /classes` et `GET /classes/{id}` filtrés pour `ENSEIGNANT`, `403` pour `RESPONSABLE`, `POST`/`PATCH` réservés à `ADMIN`, verrouillage `findByIdForUpdate` sur `PATCH`, vérification des enseignants actifs et protection contre le retrait d'un enseignant ou l'archivage en présence de séances non clôturées, requêtes groupées sans N+1.
- **Anomalie :** Aucune.

---

## 2. Matrice des 11 endpoints métier (+ 1 technique)

| N° | Méthode | Endpoint | Controller / Service | Autorisations | Statut | Validation PostgreSQL |
|---|---|---|---|---|---|---|
| T1 | `GET` | `/auth/csrf` | `AuthController` | Public | `DONE` | `NOT_TESTED` (Docker absent du sandbox) |
| 1 | `GET` | `/auth/session` | `AuthController` / `AuthService` | Authentifié | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 2 | `POST` | `/auth/login` | `AuthController` / `AuthService` | Public + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 3 | `POST` | `/auth/logout` | `AuthController` | Public + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 4 | `PUT` | `/auth/password` | `AuthController` / `AuthService` | Authentifié + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 5 | `GET` | `/users` | `UserController` / `UserService` | `ADMIN` | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 6 | `POST` | `/users` | `UserController` / `UserService` | `ADMIN` + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 7 | `PATCH` | `/users/{id}` | `UserController` / `UserService` | `ADMIN` + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 8 | `GET` | `/classes` | `ClassGroupController` / `ClassGroupService` | `ADMIN`, `ENSEIGNANT` | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 9 | `POST` | `/classes` | `ClassGroupController` / `ClassGroupService` | `ADMIN` + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 10 | `GET` | `/classes/{id}` | `ClassGroupController` / `ClassGroupService` | `ADMIN`, `ENSEIGNANT` (affecté) | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |
| 11 | `PATCH` | `/classes/{id}` | `ClassGroupController` / `ClassGroupService` | `ADMIN` + CSRF | `DONE` | `NOT_TESTED` (préparé dans `BackendEndToEndIT`) |

---

## 3. Résultats des tests Phase 1

- **Tests unitaires et MockMvc (`mvnw.cmd -o test`) :** `30/30` `PASS` (dont `RealCsrfFlowWebTest` : `1/1` `PASS`, `AuthControllerWebTest` : `7/7` `PASS`, `UserServiceTest` : `4/4` `PASS`, `ClassGroupServiceTest` : `4/4` `PASS`, `DevAdminInitializerTest` : `4/4` `PASS`, `GlobalExceptionHandlerTest` : `6/6` `PASS`, `ApiErrorTest` : `2/2` `PASS`, `UserAndClassControllersWebTest` : `2/2` `PASS`).
- **Tests PostgreSQL Testcontainers (`*IT`) :** `BLOCKED` dans le sandbox Windows (`wsl` inaccessible : `Wsl/E_ACCESSDENIED`, `docker` absent du `PATH` Windows). Compilés sans erreur et prêts à être exécutés sous WSL Ubuntu.

# CAMPUSPRÉSENCE — RAPPORT FINAL BACKEND

**Date :** 27 novembre 2026  
**Workspace :** `D:\AGIL\agil-gestion-presences`  
**Branche :** `work/backend-phase1`  
**Commit HEAD de référence :** `955f19e208a4f205ced22d999c4bcf2720a075d2`

---

## 1. Résumé exécutif

L'ensemble du Backend CampusPrésence (`BACK-01` à `BACK-10`) est implémenté dans `backend/`, couvrant les **23 opérations REST métier** du contrat ainsi que l'endpoint technique `GET /auth/csrf` et `GET /actuator/health`.  
Tous les tests unitaires et MockMvc accessibles sous Windows (`43/43`) passent sous Java 21.0.12. Les tests d'intégration PostgreSQL (`*IT` via Testcontainers, incluant le nouveau `BackendEndToEndIT`) sont compilés et prêts, mais restent **`BLOCKED`** dans le sandbox Windows en raison de l'inaccessibilité de WSL/Docker (`Wsl/E_ACCESSDENIED`).

## 2. État initial et état final

- **Initial :** Fondation JPA/Flyway/Security + `BACK-01`..`BACK-05` non commités (11/23 opérations), 29 tests unitaires/MockMvc + 44 tests d'intégration existants.
- **Final :** Quality Gate Phase 1 réalisé (3 corrections appliquées), `BACK-06`..`BACK-10` implémentés (**23/23 opérations métier**), **43/43 tests unitaires et MockMvc** exécutés avec succès, `BackendEndToEndIT` prêt pour exécution WSL.

## 3. Architecture Backend

Architecture modulaire par domaine métier (`access`, `auth`, `user`, `student`, `classgroup`, `enrollment`, `session`, `attendance`, `statistics`, `common`, `config`) respectant le flux `HTTP -> Spring Security / CSRF -> Controller -> Service @Transactional -> Repository JPA -> PostgreSQL / Flyway`. Aucune entité JPA n'est exposée dans les réponses REST.

## 4. Backlog BACK-01 à BACK-10

| Tâche | Description | Implémentation | Validation Unit/MockMvc | Validation PostgreSQL (`*IT`) |
|---|---|---|---|---|
| `BACK-01` | Gestion globale des erreurs (`ApiError`) | `DONE` | `PASS` (8 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-02` | Authentification, session `AGIL_SESSION`, CSRF | `DONE` | `PASS` (8 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-03` | Bootstrap `ADMIN` en profil `dev` | `DONE` | `PASS` (4 tests) | `NOT_TESTED` |
| `BACK-04` | Gestion des utilisateurs et rôles | `DONE` | `PASS` (5 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-05` | Gestion des classes et affectations | `DONE` | `PASS` (5 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-06` | Gestion des étudiants | `DONE` | `PASS` (4 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-07` | Gestion des inscriptions | `DONE` | `PASS` (3 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-08` | Gestion des séances et transitions | `DONE` | `PASS` (3 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-09` | Feuilles de présence et concurrence | `DONE` | `PASS` (2 tests) | `NOT_TESTED` (sandbox sans Docker) |
| `BACK-10` | Historique et statistiques | `DONE` | `PASS` (4 tests) | `NOT_TESTED` (sandbox sans Docker) |

## 5. Matrice des 23 opérations REST (+ 2 techniques)

| N° | Méthode | Endpoint | Rôles autorisés | Codes HTTP | Compatibilité Frontend |
|---|---|---|---|---|---|
| T1 | `GET` | `/auth/csrf` *(technique)* | Public | 200 | À intégrer (`X-XSRF-TOKEN`) |
| T2 | `GET` | `/actuator/health` *(technique)* | Public | 200 | — |
| 1 | `GET` | `/auth/session` | Authentifié | 200, 401 | Compatible |
| 2 | `POST` | `/auth/login` | Public + CSRF | 200, 400, 401, 403 | Compatible (CSRF requis) |
| 3 | `POST` | `/auth/logout` | Public + CSRF | 204, 403 | Compatible (CSRF requis) |
| 4 | `PUT` | `/auth/password` | Authentifié + CSRF | 204, 400, 401, 403 | Compatible (`demoMode` à lever) |
| 5 | `GET` | `/users` | `ADMIN` | 200, 401, 403 | Compatible |
| 6 | `POST` | `/users` | `ADMIN` + CSRF | 201, 400, 401, 403, 409 | `CreatedUserView.temporaryPassword` à afficher |
| 7 | `PATCH` | `/users/{id}` | `ADMIN` + CSRF | 200, 400, 401, 403, 404, 409 | Compatible |
| 8 | `GET` | `/classes` | `ADMIN`, `ENSEIGNANT` | 200, 401, 403 | Compatible |
| 9 | `POST` | `/classes` | `ADMIN` + CSRF | 201, 400, 401, 403 | Compatible |
| 10 | `GET` | `/classes/{id}` | `ADMIN`, `ENSEIGNANT` (affecté) | 200, 401, 403, 404 | Compatible |
| 11 | `PATCH` | `/classes/{id}` | `ADMIN` + CSRF | 200, 400, 401, 403, 404, 409 | Compatible |
| 12 | `GET` | `/students` | `ADMIN` | 200, 401, 403 | Compatible |
| 13 | `POST` | `/students` | `ADMIN` + CSRF | 201, 400, 401, 403, 409 | Compatible |
| 14 | `PATCH` | `/students/{id}` | `ADMIN` + CSRF | 200, 400, 401, 403, 404, 409 | Compatible |
| 15 | `GET` | `/students/{id}/history` | Authentifié (périmètre) | 200, 401, 403, 404 | Compatible |
| 16 | `POST` | `/classes/{id}/enrollments` | `ADMIN` + CSRF | 201, 400, 401, 403, 404, 409 | Compatible |
| 17 | `PATCH` | `/classes/{id}/enrollments/{enrollmentId}` | `ADMIN` + CSRF | 200, 400, 401, 403, 404, 409 | Compatible |
| 18 | `POST` | `/classes/{id}/sessions` | `ENSEIGNANT` (affecté) + CSRF | 201, 400, 401, 403, 404, 409 | Compatible |
| 19 | `GET` | `/sessions/{id}` | `ADMIN`, `ENSEIGNANT` (affecté) | 200, 401, 403, 404 | Compatible |
| 20 | `POST` | `/sessions/{id}/transition` | `ENSEIGNANT` (titulaire) + CSRF | 200, 400, 401, 403, 404, 409 | Compatible |
| 21 | `GET` | `/sessions/{id}/attendance` | `ADMIN`, `ENSEIGNANT` (affecté) | 200, 401, 403, 404 | Compatible |
| 22 | `PUT` | `/sessions/{id}/attendance` | `ENSEIGNANT` (titulaire) + CSRF | 200, 400, 401, 403, 404, 409 | Compatible |
| 23 | `GET` | `/statistics` | Authentifié (périmètre) | 200, 401, 403, 404 | Compatible |

## 6. Traçabilité des exigences (EF-01 à EF-08) et décisions métier

- `EF-01` (Classes) -> `BACK-05`
- `EF-02` (Étudiants) -> `BACK-06`
- `EF-03` (Inscriptions) -> `BACK-07`
- `EF-04` (Séances) -> `BACK-08`
- `EF-05` (Feuilles de présence) -> `BACK-09`
- `EF-06` / `EF-07` / `EF-08` (Historique & Statistiques) -> `BACK-10`
- **Décisions techniques validées Backend (`DECISIONS.md`) :** `D-01` à `D-04`, `D-06` à `D-18`.
- **Hypothèses provisoires appliquées (validation conjointe requise) :**
  - `D-05` : Protection CSRF SPA active (`XSRF-TOKEN` + `X-XSRF-TOKEN` + `GET /auth/csrf`).
  - `Q-01` : `RETARD` distinct de `PRESENT` et `ABSENT`.
  - `Q-02` : Absences justifiées hors MVP (`justified = false`).
  - `Q-03` / `Q-04` : Séances `CLOTUREE` uniquement, agrégation pondérée, seuil d'alerte inclusif à 20 % (`RESPONSABLE` uniquement).
  - `Q-06` / `Q-07` / `Q-09` : Pas d'état `ANNULEE`, pas de modification après clôture, sauvegarde partielle permise, clôture incomplète ou à roster vide bloquée.
  - `Q-08` / `Q-11` / `Q-12` / `Q-15` : Périmètre strict enseignant, `CreatedUserView.temporaryPassword`, pas de suppression physique, blocage archivage/retrait si séances non clôturées.

## 7. Sécurité, base de données, concurrence et performance

- **Sécurité :** BCrypt (`{bcrypt}`), session `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`, `8h`), rotation d'ID de session, `ActiveUserSessionFilter`, CSRF SPA, CORS strict, aucun `AuthenticationManager` en mémoire générant un mot de passe.
- **Base de données :** Flyway `V1__init_schema.sql` intact, `ddl-auto: validate`, base persistante `agil_presences` intacte.
- **Concurrence :** `PESSIMISTIC_WRITE` sur `UserAccountRepository.findByRoleAndActiveTrueForUpdate`, `ClassGroupRepository.findByIdForUpdate`, `ClassSessionRepository.findByIdForUpdate`, et `PESSIMISTIC_FORCE_INCREMENT` sur `ClassSessionRepository.findByIdForAttendanceUpdate`.
- **Performance :** Requêtes groupées (`countActiveStudents`, `countClosedSessionsByClass`, `aggregateClosedByClass`, `aggregateClosedByStudent`) et `join fetch` / `@EntityGraph` sans N+1.

## 8. Résultats des tests et verdict

- **Compilation Java 21 (`backend/`) :** `PASS` (59 classes principales + 25 classes de test).
- **Tests unitaires et MockMvc (`mvnw.cmd -o test`) :** **43/43 `PASS`** (0 échec, 0 erreur, 0 ignoré).
- **Tests PostgreSQL Testcontainers (`*IT` via `mvnw verify`) :** **`BLOCKED`** dans le sandbox Windows (`wsl` inaccessible). À exécuter sous WSL Ubuntu avec la commande fournie dans `backend/docs/RUN_BACKEND.md`.
- **Verdict :** **`BACKEND_IMPLEMENTED_VALIDATION_PENDING`** (implémentation complète 23/23 et 43/43 tests unitaires/MockMvc réussis ; validation finale sur PostgreSQL réel Testcontainers en attente d'exécution sous WSL + arbitrage conjoint des questions métier ouvertes `Q-01`..`Q-15` et `D-05`).

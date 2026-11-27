# CAMPUSPRÉSENCE — RAPPORT D’IMPLÉMENTATION BACKEND PHASE 2 (BACK-06 À BACK-10)

**Date :** 27 novembre 2026  
**Branche :** `work/backend-phase1`  
**Périmètre :** `BACK-06` à `BACK-10` (12 opérations REST métier complémentaires, portant le contrat à 23/23 opérations)

---

## 1. Synthèse de la Phase 2

| Tâche | Endpoints | Composants créés / modifiés | Statut |
|---|---|---|---|
| `BACK-06` | `GET /students`, `POST /students`, `PATCH /students/{id}` | `StudentService`, `StudentController`, `StudentServiceTest` | `DONE` (Unit + MockMvc `PASS`) |
| `BACK-07` | `POST /classes/{id}/enrollments`, `PATCH /classes/{id}/enrollments/{enrollmentId}` | `EnrollmentService`, `EnrollmentController`, `EnrollmentServiceTest` | `DONE` (Unit + MockMvc `PASS`) |
| `BACK-08` | `POST /classes/{id}/sessions`, `GET /sessions/{id}`, `POST /sessions/{id}/transition` | `SessionService`, `SessionController`, `SessionServiceTest` | `DONE` (Unit + MockMvc `PASS`) |
| `BACK-09` | `GET /sessions/{id}/attendance`, `PUT /sessions/{id}/attendance` | `AttendanceService`, `AttendanceController`, `AttendanceServiceTest` | `DONE` (Unit + MockMvc `PASS`) |
| `BACK-10` | `GET /students/{id}/history`, `GET /statistics` | `StatisticsService`, `StatisticsController`, `StatisticsServiceTest`, requêtes `ClassSessionRepository` & `AttendanceRecordRepository` | `DONE` (Unit + MockMvc `PASS`) |

---

## 2. Détails d’implémentation par domaine

### BACK-06 — Étudiants (`StudentService`, `StudentController`)
- Accès réservé à `ADMIN` (`AccessPolicy.requireRole(actor, Role.ADMIN)`).
- Normalisation des champs (`trim()`, e-mail vide converti en `null` en base et restitué en `""` dans `StudentView`).
- Unicité du numéro d'inscription insensible à la casse (`existsByRegistrationIgnoreCase`, `existsByRegistrationIgnoreCaseAndIdNot`, doublon -> `409 Conflict` `Messages.REGISTRATION_TAKEN`, doublon concurrent -> `uk_students_registration` traduit en `409`).
- Désactivation logique uniquement (`active=false`), préservant toutes les inscriptions, rosters figés et présences historiques.

### BACK-07 — Inscriptions (`EnrollmentService`, `EnrollmentController`)
- Accès réservé à `ADMIN`.
- `POST /classes/{id}/enrollments` acquiert `ClassGroupRepository.findByIdForUpdate(classId)` (`PESSIMISTIC_WRITE`) pour sérialiser les inscriptions concurrentes sur la classe.
- Refuse l'inscription si la classe est archivée ou l'étudiant inactif (`409` `Messages.ENROLLMENT_INACTIVE`), ou si une inscription chevauche (`existsOverlapping`, `409` `Messages.ENROLLMENT_OVERLAP`).
- `PATCH /classes/{id}/enrollments/{enrollmentId}` vérifie que l'inscription existe dans la classe (`404`), n'est pas déjà clôturée (`409` `Messages.ENROLLMENT_ALREADY_ENDED`), et que `endedOn >= enrolledOn` (`400` `Messages.ENROLLMENT_END_BEFORE_START`).

### BACK-08 — Séances (`SessionService`, `SessionController`)
- `POST /classes/{id}/sessions` : réservé à `ENSEIGNANT` affecté à la classe (`findByIdForUpdate` sur la classe, refus `409` si archivée, validation `endsAt > startsAt` -> `400`).
- `GET /sessions/{id}` : accessible à `ADMIN` et `ENSEIGNANT` (affecté à la classe), via `findWithDetailsById`.
- `POST /sessions/{id}/transition` : réservé à l'enseignant titulaire de la séance (`AccessPolicy.requireSessionWriter`), avec `findByIdForUpdate` (`PESSIMISTIC_WRITE`).
  - `open` (`PLANIFIEE -> OUVERTE`) : identifie les étudiants admissibles (`findEligibleStudentIds`) et fige `session_roster`. Bloque (`409` `Messages.SESSION_NO_ELIGIBLE`) si aucun étudiant n'est admissible.
  - `close` (`OUVERTE -> CLOTUREE`) : vérifie que chaque étudiant du roster possède un `AttendanceRecord` (`409` `Messages.SESSION_INCOMPLETE` sinon). Aucune ligne manquante n'est convertie en `ABSENT`.

### BACK-09 — Feuilles de présence (`AttendanceService`, `AttendanceController`)
- `GET /sessions/{id}/attendance` : accessible à `ADMIN` et `ENSEIGNANT` affecté. Retourne les étudiants éligibles (dynamiques si `PLANIFIEE`, figés dans `session_roster` sinon), triés par nom/prénom/matricule, avec statut ou `null` si non saisi.
- `PUT /sessions/{id}/attendance` : réservé à l'enseignant titulaire (`requireSessionWriter`), charge la séance via `findByIdForAttendanceUpdate` (`PESSIMISTIC_FORCE_INCREMENT`, incrément immédiat de `revision`).
  - Vérifie `status == OUVERTE` (`409` `Messages.SHEET_NOT_OPEN`).
  - Vérifie `session.getRevision() - 1 == request.revision()` (`409` `Messages.SHEET_CHANGED` sinon, avec rollback transactionnel).
  - Rejette doublons et étudiants hors roster (`400` `Messages.SHEET_INVALID_ROWS`).
  - Sauvegarde partielle atomique : seules les lignes soumises sont créées/mises à jour ; `justified` reste `false`.

### BACK-10 — Historique et statistiques (`StatisticsService`, `StatisticsController`)
- `GET /students/{id}/history?classId=...` : accessible aux utilisateurs authentifiés dans leur périmètre (`ENSEIGNANT` limité aux étudiants inscrits ou présents dans un roster d'une de ses classes affectées, `403` `Messages.HISTORY_FORBIDDEN` sinon). Totaux calculés sur les séances `CLOTUREE` uniquement.
- `GET /statistics?classId=...` :
  - Agrégats JPQL groupés par classe (`countClosedSessionsByClass`, `aggregateClosedByClass`) sans N+1.
  - Agrégation pondérée par les observations (`AttendanceCounts.plus`) ; taux `null` si `observations == 0` ; `RETARD` distinct de `PRESENT` et `ABSENT`.
  - Liste `students` et `alertThreshold` (`StatisticsProperties.absenceThreshold`, 20 % par défaut, borne incluse `>=`) exposés uniquement pour `RESPONSABLE` (`[]` et `null` pour `ADMIN` et `ENSEIGNANT`).

---

## 3. Tests ajoutés en Phase 2

- `StudentServiceTest` (3 tests unitaires)
- `EnrollmentServiceTest` (2 tests unitaires)
- `SessionServiceTest` (2 tests unitaires)
- `AttendanceServiceTest` (1 test unitaire)
- `StatisticsServiceTest` (3 tests unitaires)
- `Phase2ControllersWebTest` (2 tests MockMvc couvrant les 12 opérations REST Phase 2)
- `BackendEndToEndIT` (scénario complet 23 étapes + test de concurrence sur le dernier `ADMIN` actif, prêt pour exécution Testcontainers PostgreSQL 17 sous WSL)

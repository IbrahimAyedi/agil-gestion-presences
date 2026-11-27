# CAMPUSPRÉSENCE — AUDIT COMPLET DU PROJET & ANALYSE DES ÉCARTS

**Date de l'audit :** 27 novembre 2026  
**Workspace audité :** `D:\AGIL\agil-gestion-presences`  
**Branche Git locale :** `integration/local` (HEAD : `955f19e`)  
**Nature de la mission :** Audit statique approfondi et observations locales non intrusives (aucune modification de code, configuration, base de données ou état Git).

---

## 1. Résumé exécutif

Le projet **CampusPrésence** (Gestionnaire de présence des étudiants — AGIL 2026/2027) présente une asymétrie nette entre ses deux lots :

- **Frontend (`frontend/`) :** Le MVP de démonstration est **fonctionnellement complet en mode simulé (MSW)** (`4cf8163`). Il couvre les 8 exigences fonctionnelles (`EF-01` à `EF-08`), les 12 interfaces candidates (`UI-01` à `UI-12`), l'identité visuelle *Encre & Campus 2.0*, la gestion des états (chargement, vide, erreur, conflit de révision), et dispose de tests unitaires (8 tests Vitest) et E2E (12 tests Playwright sur MSW). En revanche, **5 fichiers frontend masquent ou désactivent des fonctionnalités en mode API réelle** (`demoMode === false`), et aucune intégration avec un backend réel n'a encore été exécutée.
- **Backend (`backend/`) :** Seule la **fondation technique et de persistance** est implémentée (`955f19e`) : 35 fichiers Java (entités JPA, DTOs, 6 repositories, `AccessPolicy`, configuration Security/CORS/Jackson, exceptions métier) et la migration Flyway `V1__init_schema.sql`. **Aucun contrôleur REST (`@RestController`), aucun service métier (`@Service`), aucun gestionnaire global d'exceptions (`@RestControllerAdvice`) et aucun endpoint d'authentification (`/auth/login`, `/auth/logout`, `/auth/session`) n'existent à ce jour.**
- **Base de données :** Le schéma SQL défini dans `V1__init_schema.sql` est cohérent avec les entités JPA et le contrat frontend, mais aucune instance PostgreSQL, Backend ou Frontend n'était active lors de l'audit.
- **Décisions métier (Q-01 à Q-15) :** Les 15 questions ouvertes recensées côté frontend restent à l'état de **propositions / hypothèses provisoires** (seuil d'alerte à 20 %, traitement des retards, absences justifiées hors MVP, etc.) en l'absence d'approbation formelle conjointe et des documents académiques d'origine absents du dépôt.

**Verdict global : `NOT READY`** — L'application n'est pas intégrable ni livrable en production en l'état : toute la couche API REST et métier backend reste à implémenter, et l'intégration réelle Frontend/Backend reste à réaliser et valider.

---

## 2. Périmètre, méthode et limites

### Périmètre
- Dépôt complet dans `D:\AGIL\agil-gestion-presences`, incluant `frontend/`, `backend/`, `docs/`, `specs/` et la racine.
- Références de gouvernance : `AGENTS.md`, `docs/backend/DECISIONS.md`, `specs/001-frontend-mvp/*`, `docs/frontend/analysis/*`.

### Méthode et conventions de statut
- Inspection statique des fichiers sources, schémas SQL, DTOs, contrats, configurations et rapports de tests existants (`backend/target/surefire-reports/`).
- Vérification non intrusive de l'état Git et des ports locaux (`5173`, `5174`, `5432`, `8080`).
- Statuts utilisés :
  - `PASS` : contrôle validé par une preuve directe observée.
  - `FAIL` : échec confirmé.
  - `PARTIAL` : couverture ou implémentation incomplète.
  - `MISSING` : élément attendu absent après inspection.
  - `NOT_TESTED` : non exécuté durant cet audit (ou jamais exécuté localement).
  - `NOT_VERIFIED` : preuve insuffisante ou document source absent.
  - `BLOCKED` : vérification empêchée par un obstacle identifié.
  - `NOT_APPLICABLE` : hors périmètre.

### Limites
- **Absence des documents académiques d'origine :** Les fichiers `Session_et_cadrage_projet_presence (1).md` et `Dossier_complet_projet_gestion_presences (1).pdf` cités dans `docs/frontend/analysis/FRONTEND_FUNCTIONAL_ANALYSIS.md` (lignes 11–12) sont absents du workspace. La conformité directe à ces sources est donc `NOT_VERIFIED` et s'appuie sur les documents d'analyse dérivés.
- **Aucune exécution dynamique :** Conformément aux règles d'audit, aucune compilation, aucun test (`npm test`, `mvnw verify`), aucun conteneur Docker et aucune requête vers le dépôt distant n'ont été lancés.
- **Services locaux inactifs :** Lors de la vérification des ports locaux (`5173`, `5174`, `5432`, `8080`) et de `GET http://127.0.0.1:8080/actuator/health`, aucun service actif n'a répondu (connexion refusée / impossible).

---

## 3. État Git et architecture actuelle

### État Git observé
| Élément | Valeur observée |
| --- | --- |
| Branche courante | `integration/local` |
| HEAD local | `955f19e feat(backend): add Spring Boot backend foundation` |
| Commits précédents | `4cf8163 feat(frontend): deliver CampusPresence attendance management MVP`<br>`75ed5fe Initial commit` |
| Branches locales | `develop`, `feature/frontend`, `* integration/local`, `main` |
| Références distantes en cache | `origin/HEAD -> origin/main`, `origin/develop`, `origin/feature/backend`, `origin/feature/frontend`, `origin/main` |
| Modifications suivies | Aucune (`git status` propre sur les fichiers suivis) |
| Fichiers non suivis | Outillage local uniquement : `.agents/`, `.specify/` (fichiers locaux/templates/scripts), `_bmad/`, `_bmad-output/` |

### Structure du projet
- **Racine :** `.gitignore`, `AGENTS.md`, `README.md`, `.specify/memory/constitution.md`.
- **Documentation & Spécifications :** `docs/backend/DECISIONS.md`, `docs/frontend/ENVIRONMENT_SETUP.md`, `docs/frontend/analysis/*` (5 documents), `specs/001-frontend-mvp/*` (9 documents).
- **Frontend (`frontend/`) :** Application React 19 / TypeScript 5.9 / Vite 7.3 / Tailwind CSS 4.1 / shadcn/ui / TanStack Query 5.90 / React Hook Form + Zod 4.3 / Recharts 3.7 / MSW 2.12 / Vitest 4.0 / Playwright 1.58.
- **Backend (`backend/`) :** Application Java 21 / Spring Boot 3.5.16 / Maven Wrapper / Spring Web, Validation, Data JPA, Security, Actuator / Flyway / PostgreSQL 17 / Testcontainers.
- **Artefacts générés présents :** `backend/target/` (classes compilées, `surefire-reports`), `frontend/playwright-report/campus/`.

---

## 4. Référentiel des exigences

D'après `docs/frontend/analysis/FRONTEND_FUNCTIONAL_ANALYSIS.md`, `REQUIREMENTS_TRACEABILITY_MATRIX.md`, `INTERFACE_INVENTORY.md`, `OPEN_BUSINESS_DECISIONS.md` et `specs/001-frontend-mvp/spec.md` :

### Acteurs et périmètres candidats
| Acteur | Rôle attendu | Périmètre candidat |
| --- | --- | --- |
| **ADMIN** | Administration des référentiels (et comptes si validé) | Classes (création/modification/archivage), Étudiants (création/modification/désactivation), Inscriptions (création/fin), Utilisateurs (conditionnel Q-11). |
| **ENSEIGNANT** | Gestion des séances et saisie des présences | Lecture de ses classes affectées (`teacherIds`), création/ouverture/clôture de ses séances, saisie/lecture des feuilles de présence (`UI-08` à `UI-10`). |
| **RESPONSABLE** | Suivi pédagogique et détection des absences | Tableau de bord (`UI-02`), statistiques par classe et étudiants à risque (`UI-11`), historique individuel (`UI-07`). |
| **Étudiant** | Entité métier uniquement | Aucun compte de connexion dans le MVP (Q-10). |

### Exigences fonctionnelles (`EF-01` à `EF-08`) et transverses
- **EF-01 :** Gérer les classes (nom, niveau, filière, affectation enseignant, archivage éventuel).
- **EF-02 :** Gérer les étudiants (numéro d'inscription unique RM-01, prénom, nom, courriel facultatif, désactivation).
- **EF-03 :** Inscrire un étudiant connu dans une classe connue (dates d'inscription/fin, historique conservé RM-02).
- **EF-04 :** Gérer les séances d'une classe (date, horaires `endsAt > startsAt`, matière, enseignant RM-03, états `PLANIFIEE` → `OUVERTE` → `CLOTUREE` RM-06).
- **EF-05 :** Saisir les présences (`PRESENT`, `ABSENT`, `RETARD` RM-05, unicité couple séance–étudiant RM-04, verrouillage après clôture RM-07, révision optimiste).
- **EF-06 :** Consulter l'historique (par étudiant `UI-07` et par feuille de séance `UI-09`/`UI-10`).
- **EF-07 :** Calculer les statistiques (taux de présence/absence, dénominateur nul, ventilation, seuil d'alerte provisoire 20 % RM-08).
- **EF-08 :** Afficher le tableau de bord (synthèse par rôle, séances récentes, raccourci appel enseignant).
- **Transverses :** Authentification / session / reprise après expiration (`CA-S01`), gestion des comptes (`UI-03`, `CA-U01`, conditionnelle Q-11), profil et changement de mot de passe (`UI-12`, `CA-U02`, conditionnelle Q-11).

### Conflits et décisions ouvertes (`Q-01` à `Q-15`)
- Les 15 décisions de `OPEN_BUSINESS_DECISIONS.md` restent ouvertes entre les deux développeurs (notamment : `Q-01` retards, `Q-02` absences justifiées hors MVP, `Q-04` seuil 20 % inclusif, `Q-06` correction après clôture, `Q-07` annulation, `Q-08` périmètre enseignant, `Q-11` comptes et mot de passe temporaire).
- `docs/backend/DECISIONS.md` propose des réponses techniques (`D-01` à `D-18`) et métier alignées sur le mock MSW, mais marque explicitement `D-05` (CSRF désactivé), `D-14`..`D-16`, `Q-03/04/06/09` et les 5 adaptations frontend comme **proposés / à coordonner**.

---

## 5. Audit Frontend détaillé

### Architecture et qualité technique
- **Organisation (`frontend/src/`) :** Découpage clair par couches (`app/`, `lib/`, `ui/`, `mocks/`) et par domaines (`features/auth`, `features/account`, `features/classes`, `features/students`, `features/sessions`, `features/statistics`).
- **Routage & Gardes (`frontend/src/app/router.tsx`) :**
  - `ProtectedLayout` vérifie `useAuth()` et redirige vers `/connexion` en conservant l'URL cible (`state.from`).
  - `Permit` contrôle `roles` et `demo` (retourne `ApiError(403)` sinon).
  - **Restriction mode API :** La route `/utilisateurs` a `demo={true}` (ligne 58), donc inaccessible (403) hors mode démo.
- **Authentification & Cache (`frontend/src/app/auth.tsx`, `frontend/src/lib/api.ts`) :**
  - `credentials: 'include'` configuré sur `fetch` (ligne 54).
  - Timeout global `AbortSignal.timeout(15_000)`.
  - Détection 401 déclenchant `agil:session-expired` (`sessionExpiredEvent`) et purgeant les requêtes protégées du cache TanStack Query (`clearProtected`).
  - Format d'erreur attendu : `{ message: string, fields?: Record<string, string> }`.
  - **Point critique :** Si `VITE_MOCK_MODE=false` et `VITE_API_BASE_URL` est absent, `api.ts` ligne 38 lève `ApiError(0, 'Configurez l’adresse de l’API réelle...')` sans jamais basculer sur MSW.
- **Formulaires & Validation (`frontend/src/lib/schemas.ts`) :** Schémas Zod complets (`loginSchema`, `classSchema`, `studentSchema`, `userSchema`, `enrollmentSchema`, `endEnrollmentSchema`, `sessionSchema` avec `endsAt > startsAt`, `transitionSchema`, `attendanceSchema`, `passwordFormSchema`).
- **Protection de saisie (`frontend/src/features/sessions/AttendanceEditor.tsx`) :**
  - `useBlocker` bloque la navigation interne si `dirty === true`.
  - `useBeforeUnload` prévient le rechargement navigateur hors `demoMode`.
  - Détection des erreurs réseau (`status === 0`) avec bouton *« Vérifier la sauvegarde »* (`inspectSaved`) et conflits `409` avec rechargement contrôlé.
  - Confirmation explicite pour le marquage collectif *« Tous présents »* si des retards/absences existent déjà.
- **Design System & Accessibilité :** Palette *Encre & Campus 2.0* (`styles.css`), focus trap sur le menu mobile (`Layout.tsx` lignes 64–78), `aria-pressed` sur les boutons de présence, icônes + libellés textuels. Conformité WCAG complète déclarée `NOT_VERIFIED` dans `DELIVERY.md`.

### Écarts identifiés pour le passage en mode API réelle
Cinq fichiers (`docs/backend/DECISIONS.md` l. 42) masquent des fonctionnalités lorsque `demoMode === false` :
1. `frontend/src/app/router.tsx:58` — route `/utilisateurs` bloquée en 403 (`demo`).
2. `frontend/src/app/Layout.tsx:29` — lien *Utilisateurs* masqué dans la barre latérale.
3. `frontend/src/features/classes/ClassEditor.tsx:19,23,38,50` — sélecteur d'enseignant affecté masqué (`teacherIds` non envoyé). **Bloquant pour le parcours enseignant** (un enseignant ne peut voir aucune classe sans affectation).
4. `frontend/src/features/account/ProfileDialog.tsx:34-45` — formulaire de changement de mot de passe masqué.
5. `frontend/src/features/statistics/Dashboard.tsx:72-73,80` — indicateur *Comptes* masqué.
6. `frontend/src/features/account/UsersPage.tsx` — ne gère pas encore l'affichage du champ `temporaryPassword` retourné à la création (`CreatedUserView`).

---

## 6. Audit Backend détaillé

### Architecture actuelle (`backend/src/main/java/com/agil/presences/`)
| Domaine / Package | Classes présentes | Couches manquantes | Statut |
| --- | --- | --- | --- |
| `config` | `ApplicationConfig` (`PasswordEncoder` BCrypt), `CorsProperties`, `SecurityConfig` | Ouverture endpoints `/auth/login`, `/auth/logout`, `/auth/session`, `UserDetailsService` / gestion session | `PARTIAL` |
| `common` | `BaseEntity`, `BusinessException`, `ErrorType`, `Messages`, `Actor`, `ApiError` | `@RestControllerAdvice` (`GlobalExceptionHandler`) pour traduire `BusinessException`, `MethodArgumentNotValidException`, `OptimisticLockingFailureException`, `PessimisticLockingFailureException` en JSON `ApiError` | `PARTIAL` |
| `access` | `AccessPolicy` (`requireRole`, `visibleClasses`, `visibleClassIds`, `requireClass`, `requireSessionWriter`) | Tests unitaires/intégration dédiés avec contrôleurs | `PARTIAL` |
| `auth` | *Aucune classe* | `AuthController`, `AuthService`, DTO `LoginRequest`, chargement `Actor` en session HTTP (`AGIL_SESSION`) | `MISSING` |
| `user` | `Role`, `UserAccount`, `UserAccountRepository`, `UserDtos` | `UserController`, `UserService` (génération mot de passe temporaire, unicité email, protection auto-désactivation/séances ouvertes) | `PARTIAL` |
| `classgroup` | `ClassGroup`, `ClassGroupRepository`, `ClassGroupDtos` | `ClassGroupController`, `ClassGroupService` (comptage inscrits actifs, validation `teacherIds`, contrôle séances non clôturées lors désaffectation) | `PARTIAL` |
| `student` | `Student`, `StudentRepository`, `StudentDtos` | `StudentController`, `StudentService` (unicité `registration`, conversion `""` → `null` pour email, désactivation) | `PARTIAL` |
| `enrollment` | `Enrollment`, `EnrollmentRepository`, `EnrollmentDtos` | `EnrollmentController`, `EnrollmentService` (verrou classe `findByIdForUpdate`, chevauchement `existsOverlapping`, `endedOn >= enrolledOn`) | `PARTIAL` |
| `session` | `ClassSession`, `SessionStatus`, `ClassSessionRepository`, `SessionDtos` | `SessionController`, `SessionService` (création, contrôle `endsAt > startsAt`, transitions `open`/`close` avec gel du roster et complétude feuille) | `PARTIAL` |
| `attendance` | `AttendanceRecord`, `AttendanceStatus`, `AttendanceRecordRepository`, `AttendanceDtos` | `AttendanceController`, `AttendanceService` (utilisation de `findByIdForAttendanceUpdate` + `PESSIMISTIC_FORCE_INCREMENT`, traduction `LockTimeoutException`/`PessimisticLockingFailureException` en 409) | `PARTIAL` |
| `statistics` | `AttendanceCounts`, `StatisticsDtos`, `StatisticsProperties` | `StatisticsController`, `StatisticsService` (requêtes d'agrégation dans `AttendanceRecordRepository`, calcul `atRisk`, `recentSessions`, `StudentHistory`) | `PARTIAL` |

### Points techniques vérifiés dans le code Backend
- **Sécurité (`SecurityConfig.java`) :** Session `IF_REQUIRED`, cookie `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`, `timeout: 8h`), CSRF désactivé (D-05), CORS sur `allowedOrigins` (`http://127.0.0.1:5173` par défaut) avec `allowCredentials(true)`. Erreurs 401/403 renvoyées en JSON `ApiError`.
- **Concurrence (`ClassSession.java`, `ClassSessionRepository.java`) :** `@Version` sur `revision` et requête `findByIdForAttendanceUpdate` avec `PESSIMISTIC_FORCE_INCREMENT` prête à l'emploi.
- **Jackson (`application.yml:19-23`) :** `write-dates-as-timestamps: false` et sérialisation des `null` activée (conforme aux tests `=== null` du frontend).

---

## 7. Audit PostgreSQL et Flyway

### Migration `V1__init_schema.sql` vs Entités JPA
| Table SQL | Colonnes & Contraintes clés | Entité JPA correspondante | Cohérence statique |
| --- | --- | --- | --- |
| `users` | `id UUID PK`, `email VARCHAR(160)`, `uk_users_email` (`lower(email)`), `ck_users_role` | `UserAccount` | `PASS` |
| `classes` | `id UUID PK`, `name`, `level`, `program`, `archived` | `ClassGroup` | `PASS` |
| `class_teachers` | `(class_id, teacher_id) PK`, FK `classes` (`ON DELETE CASCADE`), FK `users` | `ClassGroup.teacherIds` (`@ElementCollection`) | `PASS` |
| `students` | `id UUID PK`, `registration VARCHAR(30)`, `uk_students_registration` (`upper(registration)`), `email` nullable | `Student` | `PASS` |
| `enrollments` | `id UUID PK`, FK `classes`, FK `students`, `enrolled_on`, `ended_on`, `ck_enrollments_period` | `Enrollment` | `PASS` |
| `class_sessions` | `id UUID PK`, FK `classes`, FK `users`, `ck_class_sessions_status`, `ck_class_sessions_hours`, `ck_class_sessions_revision` | `ClassSession` | `PASS` |
| `session_roster` | `(session_id, student_id) PK`, FK `class_sessions` (`ON DELETE CASCADE`), FK `students` | `ClassSession.rosterStudentIds` (`@ElementCollection`) | `PASS` |
| `attendance_records` | `id UUID PK`, `uk_attendance_session_student`, `fk_attendance_roster` vers `session_roster`, `ck_attendance_status` | `AttendanceRecord` | `PASS` |

- **Schéma constaté en exécution :** Aucun serveur PostgreSQL local n'était actif lors de cet audit (`NOT_VERIFIED` à l'exécution durant cette session). Les données historiques mentionnaient une migration V1 réussie le 27/11/2026 ; la validation Hibernate (`ddl-auto: validate`) reste à confirmer via `mvnw verify` avec Docker/Testcontainers.

---

## 8. Matrice des interfaces et des rôles

| ID | Interface | Fichier Frontend | Route | Rôles autorisés | État Mode Démo (MSW) | État Mode API réelle |
| --- | --- | --- | --- | --- | --- | --- |
| UI-01 | Authentification | `features/auth/Login.tsx` | `/connexion` | Public | `PASS` (MSW) | `PARTIAL` (prête, `/auth/login` absent) |
| UI-02 | Tableau de bord | `features/statistics/Dashboard.tsx` | `/` | ADMIN, ENSEIGNANT, RESPONSABLE | `PASS` (MSW) | `PARTIAL` (tuile Comptes masquée, `/statistics` absent) |
| UI-03 | Gestion utilisateurs | `features/account/UsersPage.tsx` | `/utilisateurs` | ADMIN | `PASS` (MSW) | `MISSING` (bloquée 403 via `demo`, `/users` absent) |
| UI-04 | Gestion des classes | `features/classes/ClassList.tsx`, `ClassEditor.tsx` | `/classes` | ADMIN, ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (`teacherIds` masqué dans `ClassEditor`, `/classes` absent) |
| UI-05 | Détail classe & inscriptions | `features/classes/ClassDetailPage.tsx`, `EnrollmentForms.tsx` | `/classes/:classId` | ADMIN, ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (`/classes/:id`, `/enrollments` absents) |
| UI-06 | Gestion des étudiants | `features/students/StudentList.tsx`, `StudentEditor.tsx` | `/etudiants` | ADMIN | `PASS` (MSW) | `PARTIAL` (`/students` absent) |
| UI-07 | Historique étudiant | `features/students/StudentHistoryPage.tsx` | `/historique/:studentId` | Tous selon périmètre | `PASS` (MSW) | `PARTIAL` (`/students/:id/history` absent) |
| UI-08 | Liste séances classe | `features/sessions/SessionList.tsx` | `/classes/:classId?vue=seances` | ADMIN, ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (`POST /classes/:id/sessions` absent) |
| UI-09 | Détail de séance | `features/sessions/SessionPage.tsx` | `/seances/:sessionId` | ADMIN, ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (`/sessions/:id`, `/transition` absents) |
| UI-10 | Feuille de présence | `features/sessions/AttendanceEditor.tsx` | `/seances/:sessionId` | ADMIN (lecture), ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (`/sessions/:id/attendance` absent) |
| UI-11 | Statistiques & risques | `features/statistics/StatisticsPage.tsx` | `/statistiques` | RESPONSABLE | `PASS` (MSW) | `PARTIAL` (`/statistics` absent) |
| UI-12 | Profil & mot de passe | `features/account/ProfileDialog.tsx` | Dialogue global | Tous authentifiés | `PASS` (MSW) | `PARTIAL` (formulaire masqué, `/auth/password` absent) |

---

## 9. Matrice exhaustive des contrats API

Références : `specs/001-frontend-mvp/contracts.md`, `frontend/src/lib/api.ts`, `frontend/src/lib/types.ts`, `frontend/src/mocks/handlers.ts` vs `backend/src/main/java/`.

| Cap. | Fonctionnalité | Méthode | Endpoint attendu | Endpoint réel Backend | Type Frontend | DTO Backend | MSW | Sécurité attendue | Compatibilité | Preuve | Action restante |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| BE-01 | Session courante | `GET` | `/auth/session` | `MISSING` | `User` | `UserView` | `PASS` | Authentifié (401 sinon) | `MISSING` | `api.ts:97`, `UserDtos.java:14` | Créer `AuthController` + `permitAll`/session |
| BE-01 | Connexion | `POST` | `/auth/login` | `MISSING` | `{email,password}` → `User` | `UserView` (req. absente) | `PASS` | Public (401 si invalide) | `MISSING` | `api.ts:98`, `SecurityConfig.java:53` | Créer `LoginRequest`, `AuthController`, `UserDetailsService` |
| BE-01 | Déconnexion | `POST` | `/auth/logout` | `MISSING` | `void` (204) | *Aucun* | `PASS` | Authentifié / Public | `MISSING` | `api.ts:99` | Créer `POST /auth/logout` invalidant la session |
| BE-10 | Changer mot de passe | `PUT` | `/auth/password` | `MISSING` | `{current,next}` → `void` | `PasswordChangeRequest` | `PASS` | Authentifié | `MISSING` | `api.ts:100`, `UserDtos.java:49` | Créer endpoint + vérification BCrypt + UI `ProfileDialog` |
| BE-02 | Lister utilisateurs | `GET` | `/users` | `MISSING` | `User[]` | `UserView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:132`, `UserDtos.java:14` | Créer `UserController` + `UserService`, ouvrir `/utilisateurs` |
| BE-02 | Créer utilisateur | `POST` | `/users` | `MISSING` | `UserInput` → `User` | `UserCreateRequest` → `CreatedUserView` | `PASS` | `ADMIN` | `PARTIAL` | `UserDtos.java:24` | Créer endpoint + afficher `temporaryPassword` côté UI |
| BE-02 | Modifier utilisateur | `PATCH` | `/users/:id` | `MISSING` | `Partial<UserInput & {active}>` → `User` | `UserUpdateRequest` → `UserView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:134`, `UserDtos.java:41` | Créer endpoint + règles auto-modification/séances |
| BE-03 | Lister classes | `GET` | `/classes` | `MISSING` | `ClassGroup[]` | `ClassGroupView` | `PASS` | `ADMIN`, `ENSEIGNANT` | `MISSING` | `api.ts:102`, `ClassGroupDtos.java:16` | Créer `ClassGroupController` + `ClassGroupService` |
| BE-03 | Créer classe | `POST` | `/classes` | `MISSING` | `ClassInput` → `ClassGroup` | `ClassCreateRequest` → `ClassGroupView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:104`, `ClassGroupDtos.java:34` | Créer endpoint + débloquer `teacherIds` dans `ClassEditor` |
| BE-03 | Détail classe | `GET` | `/classes/:id` | `MISSING` | `ClassDetail` | `ClassDetailView` | `PASS` | `ADMIN`, `ENSEIGNANT` (périmètre) | `MISSING` | `api.ts:103`, `ClassGroupDtos.java:31` | Créer endpoint + `AccessPolicy.requireClass` |
| BE-03 | Modifier/archiver classe | `PATCH` | `/classes/:id` | `MISSING` | `Partial<ClassInput & {archived}>` → `ClassGroup` | `ClassUpdateRequest` → `ClassGroupView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:105`, `ClassGroupDtos.java:46` | Créer endpoint + validation `teacherIds` |
| BE-05 | Inscrire étudiant | `POST` | `/classes/:id/enrollments` | `MISSING` | `{studentId,enrolledOn}` → `Enrollment` | `EnrollmentCreateRequest` → `EnrollmentView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:115`, `EnrollmentDtos.java:13` | Créer `EnrollmentController` + verrou `findByIdForUpdate` |
| BE-05 | Terminer inscription | `PATCH` | `/classes/:id/enrollments/:enrollmentId` | `MISSING` | `{endedOn}` → `Enrollment` | `EnrollmentEndRequest` → `EnrollmentView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:117`, `EnrollmentDtos.java:25` | Créer endpoint + contrôle `endedOn >= enrolledOn` |
| BE-04 | Lister étudiants | `GET` | `/students` | `MISSING` | `Student[]` | `StudentView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:108`, `StudentDtos.java:13` | Créer `StudentController` + `StudentService` |
| BE-04 | Créer étudiant | `POST` | `/students` | `MISSING` | `StudentInput` → `Student` | `StudentCreateRequest` → `StudentView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:109`, `StudentDtos.java:27` | Créer endpoint + unicité `registration` (409) |
| BE-04 | Modifier/désactiver étudiant | `PATCH` | `/students/:id` | `MISSING` | `Partial<StudentInput & {active}>` → `Student` | `StudentUpdateRequest` → `StudentView` | `PASS` | `ADMIN` | `MISSING` | `api.ts:110`, `StudentDtos.java:40` | Créer endpoint + conversion `email == ""` → `null` |
| BE-08 | Historique étudiant | `GET` | `/students/:id/history?classId=` | `MISSING` | `StudentHistory` | `StudentHistoryView` | `PASS` | Authentifié (périmètre rôle) | `MISSING` | `api.ts:112`, `StatisticsDtos.java:41` | Créer endpoint + contrôle périmètre enseignant |
| BE-06 | Créer séance | `POST` | `/classes/:id/sessions` | `MISSING` | `SessionInput` → `Session` | `SessionCreateRequest` → `SessionView` | `PASS` | `ENSEIGNANT` (périmètre) | `MISSING` | `api.ts:120`, `SessionDtos.java:31` | Créer `SessionController` + contrôle horaires |
| BE-06 | Détail séance | `GET` | `/sessions/:id` | `MISSING` | `Session` | `SessionView` | `PASS` | `ADMIN`, `ENSEIGNANT` (périmètre) | `MISSING` | `api.ts:122`, `SessionDtos.java:17` | Créer endpoint + `findWithDetailsById` |
| BE-06 | Transition séance | `POST` | `/sessions/:id/transition` | `MISSING` | `{action:'open'\|'close'}` → `Session` | `TransitionRequest` → `SessionView` | `PASS` | `ENSEIGNANT` titulaire | `MISSING` | `api.ts:123`, `SessionDtos.java:40` | Créer endpoint + gel roster + complétude clôture |
| BE-07 | Lire feuille présence | `GET` | `/sessions/:id/attendance` | `MISSING` | `AttendanceSheet` | `AttendanceSheetView` | `PASS` | `ADMIN`, `ENSEIGNANT` (périmètre) | `MISSING` | `api.ts:125`, `AttendanceDtos.java:20` | Créer `AttendanceController` + `AttendanceService` |
| BE-07 | Enregistrer présences | `PUT` | `/sessions/:id/attendance` | `MISSING` | `{revision,rows}` → `AttendanceSheet` | `AttendanceSaveRequest` → `AttendanceSheetView` | `PASS` | `ENSEIGNANT` titulaire | `MISSING` | `api.ts:127`, `AttendanceDtos.java:23` | Créer endpoint + `PESSIMISTIC_FORCE_INCREMENT` + 409 |
| BE-09 | Statistiques | `GET` | `/statistics?classId=` | `MISSING` | `Statistics` | `StatisticsView` | `PASS` | Authentifié (périmètre rôle) | `MISSING` | `api.ts:130`, `StatisticsDtos.java:31` | Créer `StatisticsController` + `StatisticsService` |
| — | Health Check | `GET` | `/actuator/health` | `PASS` | *Non consommé* | Actuator JSON | `NOT_APPLICABLE` | Public | `PASS` (statique) | `SecurityConfig.java:52` | Vérifier au démarrage |

---

## 10. Matrice de couverture des exigences

| ID | Exigence | Acteur | Frontend | Backend | BDD | Contrat API | Tests | Intégration | Écart principal | Statut global |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| EF-01 | Gérer les classes | ADMIN, ENSEIGNANT | `PASS` (MSW) / `PARTIAL` (API) | `PARTIAL` (Entity/DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW + IT JPA) | `MISSING` | Pas de Controller/Service ; `teacherIds` masqué en mode API | `PARTIAL` |
| EF-02 | Gérer les étudiants | ADMIN | `PASS` (MSW) | `PARTIAL` (Entity/DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW + IT JPA) | `MISSING` | Pas de Controller/Service | `PARTIAL` |
| EF-03 | Inscrire dans une classe | ADMIN | `PASS` (MSW) | `PARTIAL` (Entity/DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW + IT JPA) | `MISSING` | Pas de Controller/Service | `PARTIAL` |
| EF-04 | Gérer les séances | ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (Entity/DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW + IT JPA) | `MISSING` | Pas de Controller/Service | `PARTIAL` |
| EF-05 | Saisir les présences | ENSEIGNANT | `PASS` (MSW) | `PARTIAL` (Entity/DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW + IT JPA) | `MISSING` | Pas de Controller/Service ; concurrence REST non testée | `PARTIAL` |
| EF-06 | Consulter l'historique | RESPONSABLE, ENSEIGNANT, ADMIN | `PASS` (MSW) | `PARTIAL` (DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW + IT JPA) | `MISSING` | Pas de Controller/Service | `PARTIAL` |
| EF-07 | Calculer les statistiques | RESPONSABLE | `PASS` (MSW) | `PARTIAL` (DTO/Props) | `PASS` | `MISSING` | `PARTIAL` (FE MSW) | `MISSING` | Pas de Controller/Service/Requêtes d'agrégation ; Q-01..Q-04 ouverts | `PARTIAL` |
| EF-08 | Tableau de bord | Tous rôles | `PASS` (MSW) / `PARTIAL` (API) | `MISSING` | `PASS` | `MISSING` | `PARTIAL` (FE MSW) | `MISSING` | Dépend de BE-09 et BE-03/BE-04 | `PARTIAL` |
| TR-01 | Auth & Sessions (`CA-S01`) | Tous rôles | `PASS` (MSW) | `PARTIAL` (`SecurityConfig`) | `PASS` (`users`) | `MISSING` | `PARTIAL` (FE MSW) | `MISSING` | Endpoints `/auth/*` et `UserDetailsService` absents | `PARTIAL` |
| TR-02 | Gestion comptes (`UI-03`) | ADMIN | `PARTIAL` (masqué en API) | `PARTIAL` (Entity/DTO/Repo) | `PASS` | `MISSING` | `PARTIAL` (FE MSW) | `MISSING` | Bloquée en mode API + pas de Controller/Service + `temporaryPassword` UI | `PARTIAL` |
| TR-03 | Profil & MDP (`UI-12`) | Tous rôles | `PARTIAL` (masqué en API) | `PARTIAL` (`PasswordEncoder`, DTO) | `PASS` | `MISSING` | `PARTIAL` (FE MSW) | `MISSING` | Formulaire masqué en mode API + pas d'endpoint `PUT /auth/password` | `PARTIAL` |

---

## 11. Audit sécurité et qualité

### Constats confirmés (statiques)
- **Authentification inopérante côté Backend :** `SecurityConfig.java:50-53` exige `.anyRequest().authenticated()` sans fournir de route `/auth/login` ni de `UserDetailsService` ou d'authentification par session. Aucun utilisateur ne peut donc se connecter au backend actuel.
- **Absence de `@RestControllerAdvice` :** Sans gestionnaire global d'exceptions, toute `BusinessException` ou erreur de validation Spring (`MethodArgumentNotValidException`) produira la réponse d'erreur par défaut de Spring Boot (ou 500) au lieu du format `{ message, fields }` exigé par `api.ts:64-72`.
- **Désactivation CSRF (`SecurityConfig.java:43`, `D-05`) :** Compensée par `SameSite=Lax` et CORS strict (`http://127.0.0.1:5173`), mais reste notée **proposée** dans `DECISIONS.md` et exige que frontend et backend partagent exactement le même hôte (`127.0.0.1`).
- **Protection des données sensibles (`PASS` statique) :** `UserDtos.UserView` exclut `passwordHash` ; `application.yml:27-29` masque `message` et `stacktrace` ; `CorsProperties` valide une liste blanche stricte.
- **Qualité du code :** Code frontend et backend propre, modulaire, sans duplication notable, commentaires métier précis des deux côtés.

### Risques et contrôles non vérifiés
- **Conformité WCAG :** Déclarée `NOT_VERIFIED` dans `specs/001-frontend-mvp/DELIVERY.md:42`.
- **Tests de sécurité Backend (MockMvc / rôles / fuite inter-classes) :** `MISSING` car aucun contrôleur n'existe encore.

---

## 12. État réel des tests

| Suite de tests | Périmètre | Résultat | Preuve / Observation |
| --- | --- | --- | --- |
| Frontend `tsc --noEmit` & `eslint` | Typage et lint | `NOT_TESTED` (audit) | Historique : `PASS` rapporté dans `DELIVERY.md:14,40` |
| Frontend `vitest` (`domain.test.ts`) | Logique MSW (8 tests) | `NOT_TESTED` (audit) | Historique : `8/8 PASS` dans `DELIVERY.md:17,40` |
| Frontend `playwright` (`mvp.spec.ts`) | E2E sur MSW (12 tests) | `NOT_TESTED` (audit) | Historique : `12/12 PASS` dans `DELIVERY.md:40` |
| Backend unitaires (`ApiErrorTest`) | Sérialisation `ApiError` (2 tests) | `PASS` (rapport existant) | `backend/target/surefire-reports/com.agil.presences.common.web.ApiErrorTest.txt` : `Tests run: 2, Failures: 0, Errors: 0` |
| Backend intégration (`*IT`, 10 fichiers) | Flyway, contraintes SQL, JPA, Testcontainers | `NOT_TESTED` | `backend/target/failsafe-reports/` absent ; nécessite Docker + `mvnw verify` |
| Tests Web/Sécurité Backend (MockMvc) | Contrôleurs REST, 401/403/409 | `MISSING` | Aucun test MockMvc ni contrôleur présent |
| Tests d'intégration Full Stack (FE + BE réel) | Parcours réels sans MSW | `MISSING` | Non exécutable tant que l'API REST est absente |

---

## 13. Anomalies confirmées

1. **Absence totale de couche REST et Service Backend (`BLOCKED` pour intégration) :** `backend/src/main/java` ne contient aucun `@RestController`, `@Service` ou `@RestControllerAdvice`.
2. **Absence d'endpoints d'authentification (`BLOCKED`) :** `/auth/login`, `/auth/logout`, `/auth/session` et `/auth/password` sont absents ; `SecurityConfig` bloque tout sauf `/actuator/health`.
3. **Verrouillage volontaire de 4 fonctionnalités UI en mode API :** `router.tsx:58`, `Layout.tsx:29`, `ClassEditor.tsx:19,38`, `ProfileDialog.tsx:34` et `Dashboard.tsx:72,80` désactivent la gestion des utilisateurs, l'affectation des enseignants (indispensable au parcours `ENSEIGNANT`) et le changement de mot de passe lorsque `demoMode === false`.
4. **Absence d'affichage du `temporaryPassword` dans `UsersPage.tsx` :** Le backend prévoit `CreatedUserView(..., temporaryPassword)` (`UserDtos.java:24`), mais `UsersPage.tsx` ne l'affiche pas après création.
5. **Absence des documents académiques de cadrage dans le dépôt :** `Session_et_cadrage_projet_presence (1).md` et `Dossier_complet_projet_gestion_presences (1).pdf` manquent dans le workspace.

---

## 14. Risques potentiels

1. **Incohérence `127.0.0.1` vs `localhost` :** Comme documenté dans `backend/README.md:39` et `application.yml:54`, mélanger `localhost` et `127.0.0.1` empêche l'envoi du cookie `AGIL_SESSION` (`SameSite=Lax`) et bloque CORS.
2. **Désaccord sur les 15 règles métier ouvertes (`Q-01` à `Q-15`) :** Le backend a aligné ses DTOs et commentaires sur le comportement du mock MSW (ex. seuil 20 %, `RETARD` neutre, `justified=false`), mais ces choix restent non validés formellement par les deux développeurs.
3. **Concurrence et verrouillage pessimiste :** `findByIdForAttendanceUpdate` (`PESSIMISTIC_FORCE_INCREMENT`) doit impérativement traduire les exceptions de verrou (`PessimisticLockingFailureException`, `LockTimeoutException`) en HTTP `409` via `@RestControllerAdvice` pour que le frontend déclenche la reprise sur conflit.
4. **Données initiales (Seed) en environnement `dev` :** Sans compte `ADMIN` initial (Flyway V2 ou `ApplicationRunner` dev), personne ne peut se connecter à une base vierge pour créer les premiers utilisateurs.

---

## 15. Fonctionnalités déjà terminées

- **Frontend complet en mode démonstration MSW :** Parcours ADMIN, ENSEIGNANT et RESPONSABLE, 12 interfaces, validation Zod, protection de navigation (`useBlocker` / `useBeforeUnload`), reprise sur erreur/conflit de révision, design system *Encre & Campus 2.0*, tests unitaires et E2E sur MSW.
- **Socle Backend et Base de données :** Modèle relationnel PostgreSQL (`V1__init_schema.sql`), 6 entités JPA, 6 repositories avec requêtes `join fetch` / `@EntityGraph` / verrous, DTOs alignés sur `types.ts`, `AccessPolicy`, `SecurityConfig` (cookie `AGIL_SESSION`, CORS, JSON 401/403), `ApiError` et `BusinessException`.

---

## 16. Fonctionnalités partielles

- **Authentification & Session :** UI prête (`Login.tsx`, `auth.tsx`), `SecurityConfig` et `PasswordEncoder` prêts ; manque `AuthController`, `UserDetailsService`, gestion de session et compte `ADMIN` initial.
- **Gestion des classes, étudiants, inscriptions, séances, présences, historique, statistiques :** UI et DTOs/Repositories prêts ; manque toute la couche `@Service` et `@RestController` ainsi que la réactivation de l'affectation enseignant dans `ClassEditor.tsx`.
- **Gestion des comptes (`UI-03`) et Profil (`UI-12`) :** UI implémentée mais masquée en mode API ; manque `UserController`/`UserService`, endpoint `PUT /auth/password` et affichage du mot de passe temporaire.

---

## 17. Fonctionnalités manquantes

- **Backend :**
  - `GlobalExceptionHandler` (`@RestControllerAdvice`) mappant `BusinessException`, `@Valid`, et conflits JPA/verrous en `ApiError` (400/403/404/409).
  - `AuthController` (`/auth/login`, `/auth/logout`, `/auth/session`, `/auth/password`).
  - `UserController` & `UserService`.
  - `ClassGroupController` & `ClassGroupService`.
  - `StudentController` & `StudentService`.
  - `EnrollmentController` & `EnrollmentService`.
  - `SessionController` & `SessionService`.
  - `AttendanceController` & `AttendanceService`.
  - `StatisticsController` & `StatisticsService` + requêtes d'agrégation dans `AttendanceRecordRepository`.
  - Mécanisme d'amorçage (seed `ADMIN` par défaut en profil `dev`, sans exposer de secret dans Git).
  - Tests Web/Sécurité `MockMvc` pour tous les endpoints et contrôles d'accès.
- **Intégration Full Stack :** Raccordement réel `VITE_MOCK_MODE=false` + `VITE_API_BASE_URL=http://127.0.0.1:8080`, validation CORS + cookie `AGIL_SESSION`, et tests E2E contre le backend réel.

---

## 18. Product Backlog restant

### 1. Backend
| ID proposé | Titre | Description | Exigence liée | Responsable recommandé | Priorité | Dépendances | Critères d'acceptation | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| BACK-01 | Gestion globale des erreurs REST | Créer `@RestControllerAdvice` traduisant `BusinessException`, `MethodArgumentNotValidException` et erreurs de verrou/contrainte en `{message, fields}` avec statuts 400/403/404/409. | Transverse | Développeur Backend | P0 | — | Toutes les erreurs retournent `ApiError` JSON conforme à `api.ts`. | TO DO |
| BACK-02 | Authentification et session HTTP | Implémenter `AuthController` (`POST /auth/login`, `POST /auth/logout`, `GET /auth/session`, `PUT /auth/password`), `UserDetailsService` sur `UserAccount` (actif uniquement) et stockage session `AGIL_SESSION`. | BE-01, BE-10 | Développeur Backend | P0 | BACK-01 | Connexion pose le cookie `AGIL_SESSION`, `GET /auth/session` retourne `UserView` ou 401, `logout` invalide la session. | TO DO |
| BACK-03 | Amorce de compte ADMIN en dev | Fournir un initialisateur conditionnel (`dev`) ou script documenté créant un premier compte ADMIN si la table `users` est vide. | BE-01, BE-02 | Développeur Backend | P0 | BACK-02 | Démarrage sur base vierge permet de se connecter en ADMIN sans modifier les migrations de prod. | TO DO |
| BACK-04 | Service et API Utilisateurs | Implémenter `UserService` et `UserController` (`GET/POST /users`, `PATCH /users/:id`) avec génération de mot de passe temporaire BCrypt et règles de non-auto-désactivation / séances ouvertes. | BE-02, Q-11 | Développeur Backend | P1 | BACK-01, BACK-02 | CRUD comptes ADMIN opérationnel, 409 sur email dupliqué ou enseignant ayant séance non clôturée. | TO DO |
| BACK-05 | Service et API Classes | Implémenter `ClassGroupService` et `ClassGroupController` (`GET/POST /classes`, `GET/PATCH /classes/:id`) avec `AccessPolicy`, comptage `studentCount` et contrôle `teacherIds`. | EF-01, BE-03 | Développeur Backend | P0 | BACK-01, BACK-02 | ADMIN crée/modifie/archive ; ENSEIGNANT ne voit que ses classes (403 sinon). | TO DO |
| BACK-06 | Service et API Étudiants | Implémenter `StudentService` et `StudentController` (`GET/POST /students`, `PATCH /students/:id`) avec unicité `registration` (409) et normalisation `email` vide. | EF-02, BE-04 | Développeur Backend | P0 | BACK-01, BACK-02 | Doublon `registration` renvoie 409 avec `fields.registration`. | TO DO |
| BACK-07 | Service et API Inscriptions | Implémenter `EnrollmentService` et `EnrollmentController` (`POST /classes/:id/enrollments`, `PATCH /classes/:id/enrollments/:enrollmentId`) avec verrou classe et non-chevauchement. | EF-03, BE-05 | Développeur Backend | P0 | BACK-05, BACK-06 | Chevauchement renvoie 409 ; fin d'inscription valide `endedOn >= enrolledOn`. | TO DO |
| BACK-08 | Service et API Séances | Implémenter `SessionService` et `SessionController` (`POST /classes/:id/sessions`, `GET /sessions/:id`, `POST /sessions/:id/transition`) avec gel du roster à l'ouverture et complétude à la clôture. | EF-04, BE-06 | Développeur Backend | P0 | BACK-05, BACK-07 | Ouverture refuse classe sans étudiant admissible (409) ; clôture refuse feuille incomplète (409). | TO DO |
| BACK-09 | Service et API Feuille de présence | Implémenter `AttendanceService` et `AttendanceController` (`GET/PUT /sessions/:id/attendance`) avec `findByIdForAttendanceUpdate`, contrôle révision et unicité. | EF-05, BE-07 | Développeur Backend | P0 | BACK-08 | Conflit de révision ou verrou concurrent renvoie 409 ; lecture seule après clôture. | TO DO |
| BACK-10 | Service et API Statistiques & Historique | Implémenter `StatisticsService`, `StatisticsController` (`GET /statistics`) et `GET /students/:id/history` avec agrégats SQL, seuil 20 % (RESPONSABLE) et périmètres par rôle. | EF-06, EF-07, EF-08, BE-08, BE-09 | Développeur Backend | P0 | BACK-08, BACK-09 | Taux identiques aux règles validées ; `null` si 0 observation ; périmètre enseignant respecté. | TO DO |

### 2. Frontend
| ID proposé | Titre | Description | Exigence liée | Responsable recommandé | Priorité | Dépendances | Critères d'acceptation | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| FRONT-01 | Réactiver l'affectation enseignant en mode API | Retirer les gardes `demoMode` sur le sélecteur d'enseignant dans `ClassEditor.tsx` (après disponibilité de `GET /users` ou liste enseignants). | EF-01, BE-03 | Responsable Frontend | P0 | BACK-04, BACK-05 | Un ADMIN en mode API peut affecter un enseignant à une classe. | TO DO |
| FRONT-02 | Réactiver `UsersPage`, tuile Comptes et `ProfileDialog` en mode API | Retirer `demo` sur `/utilisateurs` (`router.tsx`), `Layout.tsx`, `Dashboard.tsx` et `ProfileDialog.tsx`. | BE-02, BE-10, Q-11 | Responsable Frontend | P1 | BACK-02, BACK-04 | ADMIN accède à `/utilisateurs` et tout utilisateur peut changer son mot de passe en mode API. | TO DO |
| FRONT-03 | Afficher le mot de passe temporaire à la création d'un compte | Adapter `UsersPage.tsx` et `api.ts` pour afficher `temporaryPassword` renvoyé par `CreatedUserView` (une seule fois). | BE-02, D-Q-11 | Responsable Frontend | P1 | BACK-04, FRONT-02 | L'ADMIN voit le mot de passe temporaire généré dans un retour explicite après création. | TO DO |

### 3. Intégration Full Stack
| ID proposé | Titre | Description | Exigence liée | Responsable recommandé | Priorité | Dépendances | Critères d'acceptation | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| INT-01 | Validation conjointe des règles `Q-01` à `Q-15` | Arbitrer et signer les 15 décisions ouvertes (seuils, retards, justifications, droits) entre les deux développeurs. | Toutes EF | Binôme FE + BE | P0 | — | Décisions consignées dans `OPEN_BUSINESS_DECISIONS.md` et `DECISIONS.md`. | TO DO |
| INT-02 | Raccordement Frontend ↔ Backend local | Configurer `.env` backend et `.env.api.local` frontend sur `127.0.0.1`, tester cookie `AGIL_SESSION`, CORS et les 3 parcours complets sans MSW. | Toutes EF | Binôme FE + BE | P0 | BACK-01..10, FRONT-01..03 | Parcours ADMIN, ENSEIGNANT, RESPONSABLE réussis de bout en bout sur PostgreSQL réel. | TO DO |

### 4. Tests, documentation et livraison
| ID proposé | Titre | Description | Exigence liée | Responsable recommandé | Priorité | Dépendances | Critères d'acceptation | Statut |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| QA-01 | Tests MockMvc & Sécurité Backend | Ajouter des tests d'intégration MockMvc couvrant tous les endpoints, 401/403 par rôle, validations 400 et conflits 409. | Sécurité, BE-01..10 | Développeur Backend | P0 | BACK-01..10 | `./mvnw verify` passe avec tous les `*IT` et tests MockMvc. | TO DO |
| QA-02 | Campagne E2E Playwright contre API réelle | Exécuter les scénarios critiques Playwright avec `VITE_MOCK_MODE=false` contre le backend Spring Boot + PostgreSQL. | EF-01..08 | Responsable Frontend | P1 | INT-02 | Tous les parcours E2E critiques passent sans MSW. | TO DO |
| QA-03 | Audit accessibilité WCAG & documentation finale | Vérifier l'accessibilité (clavier, contraste, lecteur d'écran) et mettre à jour la documentation académique avec les preuves finales. | Ergonomie, Gouvernance | Binôme FE + BE | P2 | INT-02 | Rapport de vérification WCAG et documentation à jour avant merge sur `main`. | TO DO |

---

## 19. Dépendances et ordre recommandé des travaux

1. **Étape 1 (Binôme) :** Valider `INT-01` (`Q-01` à `Q-15`, au moins les points structurants : `Q-08` affectation enseignant, `Q-11` comptes/mot de passe temporaire, `Q-01..Q-04` statistiques).
2. **Étape 2 (Backend) :** `BACK-01` (`@RestControllerAdvice`) → `BACK-02` (`AuthController` + session) → `BACK-03` (seed ADMIN dev).
3. **Étape 3 (Backend, en parallèle possible) :** `BACK-04` (Users) + `BACK-05` (Classes) + `BACK-06` (Students) → `BACK-07` (Enrollments) → `BACK-08` (Sessions) → `BACK-09` (Attendance) → `BACK-10` (Statistics & History).
4. **Étape 4 (Frontend) :** `FRONT-01`, `FRONT-02`, `FRONT-03` dès que `BACK-02`, `BACK-04` et `BACK-05` sont disponibles.
5. **Étape 5 (Qualité & Intégration) :** `QA-01` (MockMvc + `mvnw verify`) → `INT-02` (test manuel Full Stack) → `QA-02` (Playwright réel) → `QA-03`.

---

## 20. Plan de finalisation du projet

- **Jalon 1 — Socle API & Authentification :** `BACK-01`, `BACK-02`, `BACK-03`, `BACK-04`. Permet la connexion réelle avec `AGIL_SESSION` et la gestion des utilisateurs.
- **Jalon 2 — Cœur métier Référentiels & Présences :** `BACK-05` à `BACK-09` + `FRONT-01`. Débloque les parcours complets ADMIN et ENSEIGNANT sur PostgreSQL.
- **Jalon 3 — Pilotage & Statistiques :** `BACK-10` + `FRONT-02`, `FRONT-03`. Débloque le parcours RESPONSABLE et l'ensemble des 12 interfaces.
- **Jalon 4 — Recette & Publication :** `QA-01`, `INT-02`, `QA-02`, `QA-03`, puis revue humaine finale avant publication Git.

---

## 21. Commandes de validation dynamique recommandées

*(À exécuter ultérieurement lors de la campagne de validation, hors du présent audit statique.)*

**Backend (`backend/`) :**
```powershell
docker compose up -d --wait
.\mvnw.cmd test
.\mvnw.cmd verify
```

**Frontend (`frontend/`) :**
```powershell
npm.cmd run typecheck
npm.cmd run lint
npm.cmd run build
npm.cmd run build:api
npm.cmd test
$env:PLAYWRIGHT_CHANNEL = 'msedge'; npm.cmd run test:e2e; Remove-Item Env:PLAYWRIGHT_CHANNEL
```

**Vérification Health Check (une fois le backend démarré) :**
```powershell
Invoke-RestMethod -Uri http://127.0.0.1:8080/actuator/health
```

---

## 22. Inventaire des preuves et couverture du scan

- **Fichiers analysés :**
  - Gouvernance & Specs : `README.md`, `AGENTS.md`, `docs/backend/DECISIONS.md`, `docs/frontend/ENVIRONMENT_SETUP.md`, `docs/frontend/analysis/*` (5 fichiers), `specs/001-frontend-mvp/{contracts.md,spec.md,PRD.md,DELIVERY.md,tasks.md}`.
  - Frontend : `frontend/package.json`, `frontend/.env.example`, `frontend/README.md`, `frontend/src/lib/{types.ts,config.ts,api.ts,schemas.ts,queries.ts,utils.ts}`, `frontend/src/app/{router.tsx,auth.tsx,Layout.tsx}`, toutes les pages dans `frontend/src/features/*` (12 fichiers), `frontend/src/mocks/{handlers.ts,domain.ts,domain.test.ts}`, `frontend/e2e/mvp.spec.ts` (extrait).
  - Backend : `backend/pom.xml`, `backend/compose.yaml`, `backend/README.md`, `backend/src/main/resources/{application.yml,application-dev.yml,application-test.yml,db/migration/V1__init_schema.sql}`, `backend/src/main/java/com/agil/presences/` (entités, DTOs, repositories, `SecurityConfig`, `CorsProperties`, `AccessPolicy`, `ApiError`, `BusinessException`, `StatisticsProperties`), `backend/target/surefire-reports/com.agil.presences.common.web.ApiErrorTest.txt`.
- **Contrôles système :** `git status`, `git log`, `git branch -a`, `git ls-files`, `Get-NetTCPConnection`, `Invoke-RestMethod http://127.0.0.1:8080/actuator/health`.

---

## 23. Fichiers et contrôles non inspectés

- **Exclus par règle :** `node_modules/`, `.git/`, `target/` (binaires/classes), `frontend/playwright-report/campus/` (images), `frontend/public/brand/*`, `frontend/public/mockServiceWorker.js`, `frontend/package-lock.json`, fichiers `.env` privés éventuels.
- **Templates génériques non lus :** `.specify/templates/`, `.specify/scripts/`, `_bmad/`, `.agents/`.
- **Documents académiques absents du dépôt :** `Session_et_cadrage_projet_presence (1).md` et `Dossier_complet_projet_gestion_presences (1).pdf`.
- **Fichiers UI secondaires non lus en détail :** `frontend/src/ui/*`, `frontend/src/styles.css`, `frontend/src/mocks/data.ts`, `frontend/src/mocks/demo-accounts.ts`, `backend/src/test/java/**/*IT.java` (présence vérifiée via `git ls-files`, non exécutés).

---

## 24. Conclusion et verdict final

Le projet CampusPrésence dispose d'un **Frontend MVP soigné et complet en mode démonstration MSW** ainsi que d'une **fondation Backend et PostgreSQL/Flyway bien architecturée et alignée sur les contrats**. Toutefois, **aucun endpoint REST métier ni d'authentification n'est encore implémenté côté Backend**, les adaptateurs Frontend en mode API réelle masquent encore plusieurs écrans/champs critiques, et aucune intégration réelle Frontend/Backend n'a été testée.

**Verdict final : `NOT READY`**

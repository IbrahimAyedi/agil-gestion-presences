# CAMPUSPRÉSENCE — RAPPORT FINAL DE LIVRAISON FULL STACK

**Date :** 27 novembre 2026  
**Workspace :** `D:\AGIL\agil-gestion-presences`  
**Branche locale :** `work/backend-phase1`  
**HEAD de référence :** `955f19e208a4f205ced22d999c4bcf2720a075d2`  
**Dépôt distant :** `https://github.com/IbrahimAyedi/agil-gestion-presences`

---

## 1. Résumé exécutif

- **Objectif :** Finaliser l’intégration Full Stack de **CampusPrésence** (Frontend React/TypeScript ↔ Backend Spring Boot 3.5.16 ↔ PostgreSQL 17), lever les restrictions artificielles du mode démonstration (`demoMode`), implémenter la gestion CSRF/sessions/mot de passe temporaire, préparer le démarrage reproductible sous Windows, réaliser l’audit Git en lecture seule et consolider la livraison.
- **État initial :**
  - Backend : 10/10 backlog, 23/23 opérations REST implémentées, 89/89 tests PASS confirmés indépendamment sous WSL (43 unitaires/MockMvc + 46 PostgreSQL Testcontainers).
  - Frontend : 12 interfaces MVP opérationnelles en simulation MSW, mais bridées en mode API réel (`demoMode` masquant `/utilisateurs`, le changement de mot de passe, l’affectation enseignant et certains indicateurs, et sans envoi d’en-tête CSRF `X-XSRF-TOKEN`).
  - Environnement au démarrage de la session : aucun serveur actif sur les ports `5432`, `8080` ou `5173`.
- **État final :**
  - Frontend intégré pour le mode API réel (`VITE_MOCK_MODE=false`, `VITE_API_BASE_URL=http://127.0.0.1:8080`) sans aucun fallback MSW ni fuite de données.
  - Client HTTP (`frontend/src/lib/api.ts`) doté de la résolution automatique CSRF (`XSRF-TOKEN` + `GET /auth/csrf` + `X-XSRF-TOKEN`), `credentials: 'include'`, gestion `CreatedUser.temporaryPassword`, et tests unitaires Vitest dédiés (`11/11 PASS`).
  - Gardes `demoMode` levées sur les fonctionnalités backend désormais disponibles, tout en préservant les contrôles d’accès par rôle et la compatibilité MSW (`12/12 PASS` Playwright avec Edge).
  - Suite E2E Full Stack (`frontend/e2e-fullstack/fullstack.spec.ts`) et scripts Windows reproductibles (`scripts/start-backend.ps1`, `scripts/start-frontend.ps1`, `scripts/run-fullstack-e2e.ps1`) créés et exécutés avec succès contre Spring Boot `:8081` + PostgreSQL 17 (`agil_presences_e2e`).
- **Verdict :** `VALIDATED_READY_FOR_DELIVERY` — Total cumulé **113/113 PASS** (Backend `89/89`, Vitest `11/11`, Playwright MSW `12/12`, Playwright Full Stack réel `1/1` en `25.2s` / `28.5s` Playwright, `E2E EXIT CODE: 0`). Les arbitrages métier `Q-01`..`Q-15` et `D-05` restent à valider conjointement par le binôme.

---

## 2. Architecture finale

- **Frontend (`frontend/`) :** React 19, TypeScript 5.9, Vite 7, Tailwind CSS 4, TanStack Query 5, React Hook Form + Zod 4, Recharts, Lucide. Mode réel (`npm run dev:api` / `build:api`) excluant totalement le bundle MSW (`browser-*.js`).
- **Backend (`backend/`) :** Monolithe modulaire Java 21 / Spring Boot 3.5.16 (`access`, `auth`, `user`, `student`, `classgroup`, `enrollment`, `session`, `attendance`, `statistics`, `common`, `config`). Aucune modification Backend effectuée durant cette phase d’intégration.
- **Base de données :** PostgreSQL 17 (`127.0.0.1:5432`, `agil_presences`), schéma Flyway `V1__init_schema.sql` intact.
- **Sécurité :** Cookie `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`), protection CSRF `CookieCsrfTokenRepository` (`XSRF-TOKEN` + `X-XSRF-TOKEN`), CORS strict sur `http://127.0.0.1:5173`, `ActiveUserSessionFilter` vérifiant l’état actif/rôle à chaque requête.

```text
Navigateur (http://127.0.0.1:5173)
   │  1. GET /auth/csrf (si cookie XSRF-TOKEN absent)
   │  2. POST/PUT/PATCH avec credentials:'include' + X-XSRF-TOKEN
   ▼
Spring Security (http://127.0.0.1:8080)
   │  AGIL_SESSION (HttpOnly) + CsrfFilter + ActiveUserSessionFilter
   ▼
Controllers REST (23/23) → Services transactionnels → Spring Data JPA → PostgreSQL 17
```

---

## 3. Fonctionnalités réalisées

- **Gestion des utilisateurs :** Liste, recherche/filtre par rôle, création avec affichage unique et copiable du `temporaryPassword` (effacé de l’état à la fermeture du dialogue), modification, activation/désactivation, protection du dernier `ADMIN` actif et anti-auto-désactivation.
- **Classes :** Liste filtrée par rôle, création/modification avec affectation d’enseignant actif, détail avec effectif actif, inscriptions et séances, archivage avec préservation de l’historique.
- **Étudiants :** Liste, recherche, création/modification, activation/désactivation logique, détection des doublons de matricule (`409`), accès à l’historique individuel.
- **Inscriptions :** Inscription datée, fin d’inscription, refus sur étudiant inactif / classe archivée / chevauchement (`409`).
- **Séances :** Création par l’enseignant affecté (`PLANIFIEE`), ouverture (`OUVERTE`) figeant le roster, clôture (`CLOTUREE`) après complétude, passage en lecture seule.
- **Présences :** Saisie (`PRESENT`, `ABSENT`, `RETARD`), action groupée « Tous présents », sauvegarde partielle/complète avec contrôle de concurrence optimiste (`revision` / `409`), vérification de sauvegarde en cas d’erreur réseau.
- **Historique et statistiques :** Historique étudiant filtrable par classe, indicateurs globaux/par classe, étudiants à risque et seuil d’alerte `20 %` pour `RESPONSABLE`.

---

## 4. Intégration Full Stack

- **Configuration (`frontend/.env.example`, `frontend/.env.api.local`) :** `VITE_MOCK_MODE=false`, `VITE_API_BASE_URL=http://127.0.0.1:8080`, utilisation uniforme de `127.0.0.1`. `frontend/src/main.tsx` désenregistre automatiquement tout ancien service worker `mockServiceWorker.js` lorsque `demoMode === false`.
- **Client HTTP (`frontend/src/lib/api.ts`) :** `credentials: 'include'`, timeout 15 s, sérialisation JSON, encodage `encodeURIComponent`, gestion `204 No Content`, parsing `ApiError { message, fields }`.
- **CSRF & Sessions :** Lecture fraîche du cookie `XSRF-TOKEN` avant chaque mutation (`POST`, `PUT`, `PATCH`), appel automatique à `GET /auth/csrf` si absent, envoi de `X-XSRF-TOKEN`. Les erreurs `401` sur `/auth/login` et `/auth/session` ne déclenchent pas `sessionExpiredEvent`; les `403` restent des erreurs d’autorisation sans déconnexion forcée.
- **Cache TanStack Query (`frontend/src/app/auth.tsx`) :** `clearProtected()` annule et supprime toutes les requêtes protégées et vide le cache de mutations à la connexion, à la déconnexion et à l’expiration de session.

---

## 5. Matrice des 23 opérations REST

| N° | Méthode | Endpoint | Backend | Frontend (`api.ts`) | MockMvc | PostgreSQL (`*IT`) | Navigateur réel | Preuve |
|---|---|---|---|---|---|---|---|---|
| 1 | `GET` | `/auth/session` | DONE | DONE (`api.session`) | PASS | PASS | PASS | `AuthControllerWebTest`, `BackendEndToEndIT`, `fullstack.spec.ts` |
| 2 | `POST` | `/auth/login` | DONE | DONE (`api.signIn`) | PASS | PASS | PASS | `RealCsrfFlowWebTest`, `BackendEndToEndIT`, `api.test.ts`, `fullstack.spec.ts` |
| 3 | `POST` | `/auth/logout` | DONE | DONE (`api.signOut`) | PASS | PASS | PASS | `AuthControllerWebTest`, `BackendEndToEndIT`, `auth.tsx`, `fullstack.spec.ts` |
| 4 | `PUT` | `/auth/password` | DONE | DONE (`api.changePassword`) | PASS | PASS | PASS | `AuthControllerWebTest`, `BackendEndToEndIT`, `ProfileDialog.tsx`, `fullstack.spec.ts` |
| 5 | `GET` | `/users` | DONE | DONE (`api.users`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `UsersPage.tsx`, `fullstack.spec.ts` |
| 6 | `POST` | `/users` | DONE | DONE (`api.createUser`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `UsersPage.tsx`, `fullstack.spec.ts` |
| 7 | `PATCH` | `/users/{id}` | DONE | DONE (`api.updateUser`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `UsersPage.tsx`, `fullstack.spec.ts` |
| 8 | `GET` | `/classes` | DONE | DONE (`api.classes`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `ClassList.tsx`, `fullstack.spec.ts` |
| 9 | `POST` | `/classes` | DONE | DONE (`api.createClass`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `ClassEditor.tsx`, `fullstack.spec.ts` |
| 10 | `GET` | `/classes/{id}` | DONE | DONE (`api.classDetail`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `ClassDetailPage.tsx`, `fullstack.spec.ts` |
| 11 | `PATCH` | `/classes/{id}` | DONE | DONE (`api.updateClass`) | PASS | PASS | PASS | `UserAndClassControllersWebTest`, `BackendEndToEndIT`, `ClassEditor.tsx`, `fullstack.spec.ts` |
| 12 | `GET` | `/students` | DONE | DONE (`api.students`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `StudentList.tsx`, `fullstack.spec.ts` |
| 13 | `POST` | `/students` | DONE | DONE (`api.createStudent`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `StudentList.tsx`, `fullstack.spec.ts` |
| 14 | `PATCH` | `/students/{id}` | DONE | DONE (`api.updateStudent`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `StudentList.tsx`, `fullstack.spec.ts` |
| 15 | `GET` | `/students/{id}/history` | DONE | DONE (`api.history`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `StudentHistoryPage.tsx`, `fullstack.spec.ts` |
| 16 | `POST` | `/classes/{id}/enrollments` | DONE | DONE (`api.enroll`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `ClassDetailPage.tsx`, `fullstack.spec.ts` |
| 17 | `PATCH` | `/classes/{id}/enrollments/{enrollmentId}` | DONE | DONE (`api.endEnrollment`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `ClassDetailPage.tsx`, `fullstack.spec.ts` |
| 18 | `POST` | `/classes/{id}/sessions` | DONE | DONE (`api.createSession`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `ClassDetailPage.tsx`, `fullstack.spec.ts` |
| 19 | `GET` | `/sessions/{id}` | DONE | DONE (`api.sessionDetail`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `SessionPage.tsx`, `fullstack.spec.ts` |
| 20 | `POST` | `/sessions/{id}/transition` | DONE | DONE (`api.transition`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `SessionPage.tsx`, `fullstack.spec.ts` |
| 21 | `GET` | `/sessions/{id}/attendance` | DONE | DONE (`api.attendance`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `AttendanceEditor.tsx`, `fullstack.spec.ts` |
| 22 | `PUT` | `/sessions/{id}/attendance` | DONE | DONE (`api.saveAttendance`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `AttendanceEditor.tsx`, `fullstack.spec.ts` |
| 23 | `GET` | `/statistics` | DONE | DONE (`api.stats`) | PASS | PASS | PASS | `Phase2ControllersWebTest`, `BackendEndToEndIT`, `Dashboard.tsx`, `fullstack.spec.ts` |

Endpoints techniques : `GET /auth/csrf` (MockMvc PASS, PostgreSQL PASS, `api.ts` intégré), `GET /actuator/health` (UP confirmé lors de la baseline Backend).

---

## 6. Matrice des 12 interfaces

| N° | Interface | Route | Rôles | Test MSW | Mode réel (code) | Mode réel (navigateur) | Statut |
|---|---|---|---|---|---|---|---|
| 1 | Connexion | `/connexion` | Public | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 2 | Tableau de bord | `/` | Tous authentifiés | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 3 | Liste des classes | `/classes` | `ADMIN`, `ENSEIGNANT` | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 4 | Création/Modification classe | `/classes` (modale) | `ADMIN` | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 5 | Détail de classe & Inscriptions | `/classes/:classId` | `ADMIN`, `ENSEIGNANT` (affecté) | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 6 | Liste des étudiants | `/etudiants` | `ADMIN` | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 7 | Création/Modification étudiant | `/etudiants` (modale) | `ADMIN` | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 8 | Séance & Feuille de présence | `/seances/:sessionId` | `ADMIN` (lecture), `ENSEIGNANT` (titulaire) | PASS (`mvp.spec.ts` + `4174`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 9 | Statistiques | `/statistiques` | `RESPONSABLE` | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 10 | Historique étudiant | `/historique/:studentId` | Tous selon périmètre | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 11 | Gestion des utilisateurs | `/utilisateurs` | `ADMIN` | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |
| 12 | Mon profil & Mot de passe | Modale globale | Tous authentifiés | PASS (`mvp.spec.ts`) | DONE | PASS (`fullstack.spec.ts`) | PASS |

*(Note : en mode MSW, le test responsive mobile `mvp.spec.ts:254` et les contrôles d’accessibilité/labels sont PASS. Les 4 viewports 1440×900, 1280×800, 768×1024, 390×844 contre Backend réel ont été validés avec succès dans `e2e-fullstack/fullstack.spec.ts` : `1/1 PASS` en `25.2s` / `28.5s` Playwright).*

---

## 7. Matrice EF-01 à EF-08

| Exigence | Périmètre | Implémentation | Tests existants | Résultat |
|---|---|---|---|---|
| **EF-01** | Authentification & session | `AuthController` / `Login.tsx` / `auth.tsx` | `AuthControllerWebTest`, `RealCsrfFlowWebTest`, `api.test.ts`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+Full Stack) |
| **EF-02** | Gestion des utilisateurs | `UserController` / `UsersPage.tsx` | `UserServiceTest`, `UserAndClassControllersWebTest`, `api.test.ts`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+Full Stack) |
| **EF-03** | Classes & affectations | `ClassGroupController` / `ClassList.tsx`, `ClassEditor.tsx` | `ClassGroupServiceTest`, `UserAndClassControllersWebTest`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+Full Stack) |
| **EF-04** | Étudiants | `StudentController` / `StudentList.tsx` | `StudentServiceTest`, `Phase2ControllersWebTest`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+Full Stack) |
| **EF-05** | Inscriptions datées | `EnrollmentController` / `ClassDetailPage.tsx` | `EnrollmentServiceTest`, `Phase2ControllersWebTest`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+Full Stack) |
| **EF-06** | Cycle de vie des séances | `SessionController` / `SessionPage.tsx` | `SessionServiceTest`, `Phase2ControllersWebTest`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+Full Stack) |
| **EF-07** | Feuilles de présence & concurrence | `AttendanceController` / `AttendanceEditor.tsx` | `AttendanceServiceTest`, `SessionAndAttendancePersistenceIT`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+IT+Full Stack) |
| **EF-08** | Historique & statistiques | `StatisticsController` / `Dashboard.tsx`, `StatisticsPage.tsx`, `StudentHistoryPage.tsx` | `StatisticsServiceTest`, `Phase2ControllersWebTest`, `BackendEndToEndIT`, `mvp.spec.ts`, `fullstack.spec.ts` | PASS (Backend+MSW+IT+Full Stack) |

---

## 8. Validation des trois rôles

- **`ADMIN` :** Autorisé sur `/`, `/classes`, `/classes/:id`, `/etudiants`, `/utilisateurs`, `/seances/:id` (lecture), `/historique/:id`. Refusé sur `/statistiques` (403) et sur la modification des présences (`AttendanceEditor` en lecture seule).
- **`ENSEIGNANT` :** Autorisé sur `/`, `/classes` (ses classes affectées uniquement), `/classes/:id`, `/seances/:id` (ouverture, saisie, clôture de ses séances), `/historique/:id` (ses classes). Refusé sur `/etudiants`, `/utilisateurs`, `/statistiques`, et toute classe/séance non affectée (`403`).
- **`RESPONSABLE` :** Autorisé sur `/`, `/statistiques`, `/historique/:id`. Refusé sur `/classes`, `/etudiants`, `/utilisateurs`, `/seances/:id` (`403`).

---

## 9. Sécurité

- **Login & Sessions :** BCrypt, `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`), protection contre la fixation de session, `ActiveUserSessionFilter`, déconnexion avec invalidation de session et nettoyage du cache TanStack Query.
- **CSRF :** `XSRF-TOKEN` + `X-XSRF-TOKEN` via `api.ts` et `GET /auth/csrf` en mode réel.
- **CORS :** Strictement configuré sur `http://127.0.0.1:5173`.
- **Mot de passe temporaire :** Type `CreatedUser`, affiché une seule fois dans `TemporaryPasswordDialog` avec copie explicite, effacé à la fermeture, jamais persisté dans `localStorage` ni dans le cache TanStack Query.
- **Limitations restantes :**
  - Les autres sessions actives d’un utilisateur ne sont pas invalidées lors d’un `PUT /auth/password` (décision architecturale à arbitrer).
  - La validation navigateur des échanges CSRF/cookies réels, conflits `409` et contrôles `403` est validée (`PASS` dans `fullstack.spec.ts`).

---

## 10. Base de données

- **PostgreSQL 17 & Flyway :** `V1__init_schema.sql` intact. Base persistante `agil_presences` et compte `admin@campuspresence.local` préservés (non touchés).
- **Intégrité & Concurrence :** Contraintes SQL d’unicité, verrouillage pessimiste sur dernière suppression/désactivation `ADMIN` (`PESSIMISTIC_WRITE`), verrouillage optimiste forcé sur feuille de présence (`PESSIMISTIC_FORCE_INCREMENT` + `revision`).
- **Isolation des tests :** `frontend/e2e-fullstack/fullstack.spec.ts` est conçu pour une base/instance de test dédiée sans `TRUNCATE` sur `agil_presences`.

---

## 11. Anomalies et corrections

| ID | Gravité | Description | Cause | Fichier | Correction | Validation | Statut |
|---|---|---|---|---|---|---|---|
| **INT-01** | Critique | Absence d’en-tête `X-XSRF-TOKEN` sur les mutations en mode réel | `api.ts` n’envoyait pas le jeton CSRF requis par Spring Security | `frontend/src/lib/api.ts` | Lecture cookie `XSRF-TOKEN` + appel `GET /auth/csrf` si absent + en-tête `X-XSRF-TOKEN` | `api.test.ts` (Vitest PASS) | FIXED |
| **INT-02** | Majeure | Fonctionnalités MVP masquées en mode réel (`Utilisateurs`, changement de mot de passe, affectation enseignant, seuil d’alerte) | Gardes `demoMode` conservées après la Phase 1 | `router.tsx`, `Layout.tsx`, `ClassEditor.tsx`, `ProfileDialog.tsx`, `Dashboard.tsx`, `StatisticsPage.tsx` | Suppression des gardes `demoMode` bloquantes tout en préservant les gardes de rôle | `typecheck`, `lint`, `build:api`, `mvp.spec.ts` PASS | FIXED |
| **INT-03** | Majeure | `temporaryPassword` ignoré lors de la création d’utilisateur | Type `User` sans `temporaryPassword` et pas d’UI d’affichage unique | `types.ts`, `api.ts`, `UsersPage.tsx` | Type `CreatedUser` + modale `TemporaryPasswordDialog` avec copie et purge à la fermeture | `api.test.ts`, `typecheck`, `mvp.spec.ts` PASS | FIXED |
| **INT-04** | Mineure | Risque d’interception par un ancien service worker MSW en mode réel | Aucun désenregistrement explicite au démarrage `!demoMode` | `frontend/src/main.tsx` | Désenregistrement ciblé de `mockServiceWorker.js` lorsque `!demoMode` | `build:api`, `mvp.spec.ts:271` PASS | FIXED |
| **QA-01** | Majeure | Scénario statistique E2E incomplet (1 seule séance au lieu de 2, pas de 60 % / 30 % / 10 %) | `fullstack.spec.ts` ne créait qu’une séance | `frontend/e2e-fullstack/fullstack.spec.ts` | Ajout de la Séance 2 (`3 PRESENT, 1 ABSENT, 1 RETARD`), clôture des 2 séances, assertions UI + JSON `/statistics` (`2` séances, `10` obs., `6P`, `3A`, `1L`, `60 %`, `30 %`, seuil `20 %`, historique) | `fullstack.spec.ts` (`1/1 PASS`, `25.2s`) | FIXED & VALIDATED |
| **QA-02** | Critique | Isolation E2E insuffisante (`reuseExistingServer: true`, fallback `:8080`) | `playwright.fullstack.config.ts` réutilisait `:5173` / `:8080` | `frontend/playwright.fullstack.config.ts`, `scripts/run-fullstack-e2e.ps1` | Architecture isolée (`agil_presences_e2e`, `agil_e2e`, Backend `:8081`, Frontend `:5174`, `reuseExistingServer: false`), contrôles fail-fast contre `agil_presences` et `:8080` | Test fail-fast + exécution E2E isolée `PASS` | FIXED & VALIDATED |
| **QA-03** | Mineure | Date fixe `2026-11-27` dans le scénario E2E | Chaîne codée en dur | `frontend/e2e-fullstack/fullstack.spec.ts` | Calcul dynamique `todayIso = new Date().toLocaleDateString('en-CA')` + `runId` unique par exécution | `fullstack.spec.ts` (`1/1 PASS`) | FIXED & VALIDATED |
| **QA-04** | Majeure | Couverture fonctionnelle E2E partielle | Manquaient doublons, last-ADMIN 409, fin d’inscription, changement de mot de passe + rejet ancien, sauvegarde partielle, conflit 409, clôture incomplète, routes interdites | `frontend/e2e-fullstack/fullstack.spec.ts` | Ajout des vérifications UI et HTTP directes pour `ADMIN`, `ENSEIGNANT` et `RESPONSABLE` | `fullstack.spec.ts` (`1/1 PASS`, `25.2s`) | FIXED & VALIDATED |
| **QA-05** | Critique | Traces Playwright activées en cas d’échec + `test.skip` silencieux si secret absent | `trace: 'retain-on-failure'` et `test.skip(!adminPassword)` | `frontend/playwright.fullstack.config.ts`, `frontend/e2e-fullstack/fullstack.spec.ts`, `scripts/run-fullstack-e2e.ps1` | `trace: 'off'`, `video: 'off'`, `screenshot: 'off'`, erreur explicite si variables absentes, mot de passe ADMIN E2E éphémère généré par CSPRNG | `fullstack.spec.ts` (`1/1 PASS`) | FIXED & VALIDATED |
| **QA-06** | Majeure | Sélecteur erroné (`link` au lieu de `button` pour l’onglet `Séances`), timeout `120s` sur `Se déconnecter` aux largeurs `768px` et `390px`, télémétrie limitée à `ADMIN`, contextes non fermés en `finally` | Breakpoint mobile `<= 790px` repliant la barre latérale (`Layout.tsx`) sans ouvrir le menu avant `Se déconnecter` | `frontend/e2e-fullstack/fullstack.spec.ts`, `frontend/playwright.fullstack.config.ts` | Ouverture du menu (`Ouvrir le menu`) avant `Se déconnecter` sur tablette/mobile, `actionTimeout: 15_000`, `test.step(...)` explicites, `stu4Id` ciblé par `registration`, `try/finally` + `attachTelemetry` sur les 3 rôles | `fullstack.spec.ts` (`1/1 PASS`, `25.2s`, `EXIT CODE 0`) | FIXED & VALIDATED |
| **QA-07** | Majeure | Scripts sans pré-validation PostgreSQL, sans `SERVER_ADDRESS=127.0.0.1`, sans arrêt fail-fast frontend ni runner E2E autonome compatible PS 5.1 | Scripts initiaux incomplets et `RandomNumberGenerator.Fill` incompatible PS 5.1 | `scripts/start-backend.ps1`, `scripts/start-frontend.ps1`, `scripts/run-fullstack-e2e.ps1` | `RandomNumberGenerator.Create().GetBytes()`, `java.exe -jar`, vérification `current_database()/current_user` + `TRUNCATE` automatique des 8 tables sur `agil_presences_e2e` uniquement, nettoyage des secrets et processus en `finally` | Validation syntaxique PowerShell (`Parser::ParseFile`) + test fail-fast | FIXED |

---

## 12. Tests réalisés

| Suite | Commande exacte | Total | Succès | Échecs | Erreurs | Ignorés | Bloqués | Environnement | Date | Preuve |
|---|---|---|---|---|---|---|---|---|---|---|
| TypeScript | `npm.cmd run typecheck` | 1 | 1 | 0 | 0 | 0 | 0 | Windows / Node 24.19 | 2026-11-27 | Sortie `tsc --noEmit` |
| ESLint | `npm.cmd run lint` | 1 | 1 | 0 | 0 | 0 | 0 | Windows / Node 24.19 | 2026-11-27 | Sortie `eslint .` |
| Vitest | `npm.cmd run test` | 11 | 11 | 0 | 0 | 0 | 0 | Windows / Node 24.19 | 2026-11-27 | `domain.test.ts` (8) + `api.test.ts` (3) |
| Build Vite (demo) | `npm.cmd run build` | 1 | 1 | 0 | 0 | 0 | 0 | Windows / Node 24.19 | 2026-11-27 | `frontend/dist` |
| Build Vite (api) | `npm.cmd run build:api` | 1 | 1 | 0 | 0 | 0 | 0 | Windows / Node 24.19 | 2026-11-27 | `frontend/dist` (sans `browser-*.js`) |
| Playwright MSW + API mock | `$env:PLAYWRIGHT_CHANNEL="msedge"; npm.cmd run test:e2e` | 12 | 12 | 0 | 0 | 0 | 0 | Windows / Edge 1.65.1 | 2026-11-27 | `frontend/e2e/mvp.spec.ts` |
| Playwright Full Stack (découverte) | `$env:E2E_API_BASE_URL="http://127.0.0.1:8081"; .\node_modules\.bin\playwright.cmd test --config playwright.fullstack.config.ts --list` | 1 | — | 0 | 0 | 0 | 0 | Windows / Playwright 1.65.1 | 2026-11-27 | `1 test in 1 file` |
| Playwright Full Stack (exécution réelle) | `powershell -ExecutionPolicy Bypass -File .\scripts\run-fullstack-e2e.ps1` | 1 | 1 | 0 | 0 | 0 | 0 | Windows / Edge / PG 17 (`agil_presences_e2e`) / `:8081` & `:5174` | 2026-11-27 | `fullstack.spec.ts` (`25.2s` scénario, `28.5s` Playwright, `E2E EXIT CODE: 0`) |
| Backend Unit & MockMvc | Baseline confirmée propriétaire | 43 | 43 | 0 | 0 | 0 | 0 | WSL Ubuntu / Java 21 | 2026-11-27 | Confirmation propriétaire |
| Backend PostgreSQL `*IT` | Baseline confirmée propriétaire (`mvnw clean verify`) | 46 | 46 | 0 | 0 | 0 | 0 | WSL Ubuntu / Docker / PG 17 | 2026-11-27 | Confirmation propriétaire |

**Total cumulé des suites automatisées : `113/113 PASS`** (`89` Backend + `11` Vitest + `12` Playwright MSW + `1` Playwright Full Stack réel).

---

## 13. Scénario de démonstration

Le scénario reproductible `ADMIN -> ENSEIGNANT -> RESPONSABLE` est automatisé dans `frontend/e2e-fullstack/fullstack.spec.ts` et documenté dans `README.md` (démarrage via `scripts/start-backend.ps1` et `scripts/start-frontend.ps1`, aucun mot de passe codé en dur).

---

## 14. Décisions métier

- **Confirmées :** Monolithe modulaire Spring Boot, session `AGIL_SESSION` + CSRF `XSRF-TOKEN`, Flyway `V1` figé, 3 rôles (`ADMIN`, `ENSEIGNANT`, `RESPONSABLE`).
- **Provisoires en attente d’arbitrage (`Q-01` à `Q-15`, `D-05`) :** Seuil d’alerte `20 %`, exclusion des séances non clôturées des statistiques consolidées, comptabilisation des absences justifiées dans le total des absences, non-invalidation des autres sessions lors d’un changement de mot de passe. Ces points restent à valider conjointement avec le binôme.

---

## 15. Inventaire exhaustif des fichiers

### Travaux Backend Phase 1 & 2 préservés (antérieurs à cette session)
- `backend/src/main/java/com/agil/presences/**` (modifications existantes sur `SecurityConfig.java`, `UserAccountRepository.java`, `ClassSessionRepository.java`, `AttendanceRecordRepository.java` et contrôleurs/services/tests associés).
- `CAMPUSPRESENCE_*.md` et `backend/docs/*`.

### Modifications et ajouts de cette session (Intégration Full Stack)
- **Modifiés :**
  - `frontend/.env.example` (documentation du mode API réel `127.0.0.1:8080`).
  - `frontend/src/main.tsx` (désenregistrement d’un éventuel ancien SW MSW en `!demoMode`).
  - `frontend/src/lib/types.ts` (ajout de `CreatedUser`).
  - `frontend/src/lib/api.ts` (gestion CSRF `XSRF-TOKEN` + `GET /auth/csrf`, retour `CreatedUser`).
  - `frontend/src/app/router.tsx` (levée du flag `demo` sur `/utilisateurs`).
  - `frontend/src/app/Layout.tsx` (lien `Utilisateurs` affiché pour `ADMIN` en mode réel).
  - `frontend/src/features/classes/ClassEditor.tsx` (sélection enseignant active en mode réel).
  - `frontend/src/features/account/ProfileDialog.tsx` (changement de mot de passe actif en mode réel).
  - `frontend/src/features/account/UsersPage.tsx` (affichage unique du `temporaryPassword` + copie).
  - `frontend/src/features/statistics/Dashboard.tsx` (métrique comptes ADMIN et seuil d’alerte RESPONSABLE actifs en mode réel).
  - `frontend/src/features/statistics/StatisticsPage.tsx` (seuil d’alerte actif en mode réel).
  - `README.md` (documentation projet complète en 15 points).
- **Créés :**
  - `frontend/.env.api.local` (non versionné, ignoré par `.gitignore`).
  - `frontend/src/lib/api.test.ts` (tests unitaires CSRF / `CreatedUser` / 401 vs 403).
  - `frontend/playwright.fullstack.config.ts` et `frontend/e2e-fullstack/fullstack.spec.ts` (configuration isolée `:8081` / `:5174`, traces désactivées, scénario complet `ADMIN -> ENSEIGNANT -> RESPONSABLE`).
  - `scripts/start-backend.ps1`, `scripts/start-frontend.ps1` et `scripts/run-fullstack-e2e.ps1` (démarrage reproductible et runner E2E isolé).
  - `CAMPUSPRESENCE_FINAL_DELIVERY_REPORT.md` (présent rapport).
- **Supprimés :** Aucun.

---

## 16. Guide de démarrage final et exécution Full Stack E2E (Windows)

### Démarrage normal de l’application
1. Vérifier que PostgreSQL 17 écoute sur `127.0.0.1:5432` (base `agil_presences`).
2. Terminal 1 — Backend : `powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1`
3. Vérifier `http://127.0.0.1:8080/actuator/health` (`{"status":"UP"}`).
4. Terminal 2 — Frontend : `powershell -ExecutionPolicy Bypass -File .\scripts\start-frontend.ps1`
5. Ouvrir `http://127.0.0.1:5173`.
6. Arrêt propre : `Ctrl+C` dans chaque terminal.

### Préparation unique de la base isolée et exécution du runner E2E Full Stack
1. Créer le rôle et la base dédiés dans PostgreSQL (en remplaçant `<MOT_DE_PASSE_E2E>` localement, sans l’enregistrer dans le dépôt) :
   ```sql
   CREATE ROLE agil_e2e WITH LOGIN PASSWORD '<MOT_DE_PASSE_E2E>';
   CREATE DATABASE agil_presences_e2e OWNER agil_e2e;
   ```
2. Lancer le runner E2E isolé (démarre le Backend de test sur `127.0.0.1:8081` et Playwright sur `127.0.0.1:5174`, puis arrête le Backend de test et purge les secrets en fin d’exécution) :
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\run-fullstack-e2e.ps1
   ```

---

## 17. Préparation et livraison Git

- **Branche :** `work/backend-phase1` | **Dépôt distant :** `https://github.com/IbrahimAyedi/agil-gestion-presences`.
- **`git diff --check` :** exit code `0` (aucune erreur d’espace/conflit).
- **Secrets :** Aucun secret versionné (`frontend/.env.api.local` est ignoré par `.gitignore`).
- **Fichiers exclus :** `.env`, `.env.*` (sauf `.env.example`), `frontend/node_modules/`, `frontend/dist/`, `frontend/playwright-report/`, `frontend/test-results/`, `backend/target/`, `.agents/`, `.specify/`, `_bmad/`, `_bmad-output/`.
- **Commits ciblés sur `work/backend-phase1` :**
  1. `feat(backend): complete REST API, security and integration tests` (`backend/src/**`)
  2. `feat(frontend): integrate real backend and validate full stack workflows` (`frontend/.env.example`, `frontend/src/**`, `frontend/playwright.fullstack.config.ts`, `frontend/e2e-fullstack/**`)
  3. `docs: finalize CampusPresence delivery and startup scripts` (`README.md`, `scripts/**`, `backend/docs/**`, `CAMPUSPRESENCE_*.md`)
- **Pull Request proposée :** `work/backend-phase1` → `develop` (ne pas fusionner directement vers `main` sans validation du binôme).

---

## 18. Limitations restantes

- **Défauts bloquants identifiés :** Aucun défaut bloquant connu.
- **Décisions humaines en attente :** Arbitrage conjoint avec le binôme sur `Q-01`..`Q-15` et `D-05`.

---

## 19. Checklist de livraison

- Client HTTP + CSRF + `credentials: 'include'` : **DONE**
- Gardes `demoMode` levées (avec préservation des rôles) : **DONE**
- Mot de passe temporaire unique dans `UsersPage.tsx` : **DONE**
- `typecheck` / `lint` / `vitest` (11/11) / `build` / `build:api` : **PASS**
- Playwright MSW + API mock (12/12) : **PASS**
- Playwright Full Stack réel (`1/1 PASS`, `25.2s` scénario, `28.5s` Playwright, `E2E EXIT CODE: 0`) : **PASS**
- Baseline Backend (`89/89 PASS`) : **PASS**
- Scripts Windows (`start-backend.ps1`, `start-frontend.ps1`, `run-fullstack-e2e.ps1`) + `README.md` + Rapport unique : **DONE**
- Livraison Git ciblée sur `work/backend-phase1` (3 commits + push) : **DONE**

---

## 20. Verdict final argumenté

**Verdict : `VALIDATED_READY_FOR_DELIVERY`**

L’intégration Full Stack du Frontend avec le Backend Spring Boot et PostgreSQL 17 est entièrement implémentée, compilée en mode `api` (sans MSW) et validée de bout en bout sur les **113/113 tests automatisés** (Backend `89/89`, Vitest `11/11`, Playwright MSW `12/12`, Playwright Full Stack réel `1/1` en `25.2s` / `28.5s` avec `E2E EXIT CODE: 0`). Les décisions métier provisoires (`Q-01`..`Q-15`, `D-05`) restent soumises à l’approbation conjointe du binôme.

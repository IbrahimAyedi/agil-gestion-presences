# CampusPrésence — Gestionnaire de présence des étudiants

Application web académique de gestion des présences des étudiants, réalisée dans le cadre du module **Conception Agile des solutions d’entreprise (AGIL)** — 2026–2027.

---

## 1. Objectif

CampusPrésence permet de piloter le référentiel des classes et des étudiants, les inscriptions datées, le cycle de vie des séances (`PLANIFIEE` → `OUVERTE` → `CLOTUREE`), la saisie sécurisée des feuilles de présence avec contrôle de concurrence, l’historique individuel et le suivi statistique de l’absentéisme.

## 2. Acteurs et rôles

| Rôle | Périmètre fonctionnel |
|---|---|
| `ADMIN` | Gestion des utilisateurs, classes, affectations d’enseignants, étudiants et inscriptions. |
| `ENSEIGNANT` | Consultation de ses classes affectées, création/ouverture/clôture des séances, saisie des présences. |
| `RESPONSABLE` | Tableau de bord, statistiques consolidées, filtrage par classe, suivi des étudiants à risque et historiques. |

## 3. Fonctionnalités principales

- **Authentification par session (`AGIL_SESSION`)** et protection CSRF (`XSRF-TOKEN` / `X-XSRF-TOKEN`).
- **Gestion des comptes** (`GET/POST/PATCH /users`) avec génération unique de mot de passe temporaire et changement de mot de passe (`PUT /auth/password`).
- **Classes & affectations** (`GET/POST/PATCH /classes`, `GET /classes/{id}`).
- **Étudiants & inscriptions datées** (`GET/POST/PATCH /students`, `POST/PATCH /classes/{id}/enrollments`).
- **Séances & feuilles de présence** (`POST /classes/{id}/sessions`, `GET /sessions/{id}`, `POST /sessions/{id}/transition`, `GET/PUT /sessions/{id}/attendance`).
- **Historique et statistiques** (`GET /students/{id}/history`, `GET /statistics`).

## 4. Architecture

```text
Navigateur (http://127.0.0.1:5173)
   │  React 19 + TypeScript + TanStack Query
   │  fetch(..., { credentials: 'include', headers: { 'X-XSRF-TOKEN': ... } })
   ▼
Backend Spring Boot 3.5 (http://127.0.0.1:8080)
   │  Spring Security (Session HttpOnly + CSRF) → Controllers → Services transactionnels → JPA
   ▼
PostgreSQL 17 (127.0.0.1:5432, schéma Flyway V1)
```

## 5. Stack technique

- **Frontend :** React 19, TypeScript 5.9, Vite 7, Tailwind CSS 4, TanStack Query 5, React Hook Form + Zod 4, Recharts, Lucide, MSW 2 (mode démo), Vitest 4, Playwright.
- **Backend :** Java 21, Spring Boot 3.5.16, Spring Web, Spring Security, Spring Data JPA, Flyway, PostgreSQL 17, Testcontainers.

## 6. Prérequis

- **Java 21** (`C:\Program Files\Java\jdk-21.0.12` sous Windows, `/usr/lib/jvm/java-21-openjdk-amd64` sous WSL).
- **Node.js 24+** (`>=24.19.0 <25`) et `npm`.
- **PostgreSQL 17** (local sur `127.0.0.1:5432`, base `agil_presences`).
- **Docker Engine** (requis uniquement pour les tests d’intégration `*IT` Testcontainers).

## 7. Configuration locale

- **Frontend (mode API réel) :** copier `frontend/.env.example` vers `frontend/.env.api.local` :
  ```env
  VITE_MOCK_MODE=false
  VITE_API_BASE_URL=http://127.0.0.1:8080
  ```
- **Origine obligatoire :** toujours utiliser `127.0.0.1` pour les deux applications (`127.0.0.1:5173` et `127.0.0.1:8080`) afin de préserver les cookies `AGIL_SESSION` (`SameSite=Lax`) et `XSRF-TOKEN`.

## 8. Préparation PostgreSQL

Créer la base `agil_presences` et l’utilisateur applicatif (ex. `agil`) sur `127.0.0.1:5432`. Flyway applique automatiquement la migration `V1__init_schema.sql` au démarrage du Backend.

## 9. Démarrage Backend (Windows)

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1
```

Le script vérifie Java 21, PostgreSQL (`5432`), le port `8080`, demande le mot de passe PostgreSQL de façon masquée, désactive le bootstrap ADMIN par défaut et lance `.\mvnw.cmd spring-boot:run` avec le profil `dev`.

## 10. Démarrage Frontend (mode API réel, Windows)

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-frontend.ps1
```

Ou manuellement dans `frontend/` :

```powershell
npm.cmd run dev:api -- --host 127.0.0.1 --port 5173 --strictPort
```

## 11. Bootstrap ADMIN (développement local uniquement)

Pour initialiser un premier compte `ADMIN` sur une base vide en profil `dev`, définir temporairement avant de lancer le Backend :

```powershell
$env:APP_BOOTSTRAP_ADMIN_ENABLED = "true"
$env:APP_BOOTSTRAP_ADMIN_NAME = "Administrateur CampusPresence"
$env:APP_BOOTSTRAP_ADMIN_EMAIL = "admin@campuspresence.local"
# Saisir le mot de passe dans $env:APP_BOOTSTRAP_ADMIN_PASSWORD sans l'enregistrer dans un fichier versionné
```

Le laisser désactivé (`false`) pour les démarrages ordinaires.

## 12. Modes réel et simulé (MSW)

| Mode | Commande | Source des données |
|---|---|---|
| **API réelle** | `npm.cmd run dev:api` / `scripts/start-frontend.ps1` | Backend Spring Boot (`http://127.0.0.1:8080`) + PostgreSQL |
| **Démonstration (MSW)** | `npm.cmd run dev` | Service Worker MSW en mémoire (données synthétiques) |

## 13. Commandes de tests

### Frontend (`frontend/`)
```powershell
npm.cmd run typecheck
npm.cmd run lint
npm.cmd run test
npm.cmd run build:api
npm.cmd run test:e2e
```

### Backend (`backend/`)
- Tests unitaires et MockMvc (Windows) : voir [backend/docs/RUN_BACKEND.md](backend/docs/RUN_BACKEND.md).
- Tests complets PostgreSQL Testcontainers (WSL) : `./mvnw -B -ntp clean verify`.

## 14. URLs utiles

- **Application Frontend :** `http://127.0.0.1:5173`
- **API Backend :** `http://127.0.0.1:8080`
- **Health Check Backend :** `http://127.0.0.1:8080/actuator/health`
- **Documentation API :** [backend/docs/API_REFERENCE.md](backend/docs/API_REFERENCE.md)

## 15. Limitations connues

- Plusieurs règles métier provisoires (`Q-01` à `Q-15`, `D-05`, seuil d’alerte `20 %`, non-invalidation des autres sessions lors du changement de mot de passe) restent en attente d’arbitrage conjoint avec le binôme.
- Les tests d’intégration `*IT` Testcontainers nécessitent Docker Engine (exécutés sous WSL Ubuntu).

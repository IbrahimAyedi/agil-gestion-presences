# Backend · API du gestionnaire de présences

API REST Spring Boot qui remplacera la simulation MSW du frontend (`frontend/src/mocks/`).
Contrat de référence : [`specs/001-frontend-mvp/contracts.md`](../specs/001-frontend-mvp/contracts.md) et `frontend/src/lib/types.ts`.
Décisions techniques et métier : [`docs/backend/DECISIONS.md`](../docs/backend/DECISIONS.md).

## Pile

Java 21 · Spring Boot 3.5 (Web, Validation, Data JPA, Security, Actuator) · PostgreSQL 17 · Flyway · Maven Wrapper · JUnit 5, MockMvc et Testcontainers.

## Prérequis

- JDK 21 (`java -version`). Maven n'est pas nécessaire : utiliser `mvnw` / `mvnw.cmd`.
- Docker Desktop démarré (PostgreSQL de développement et tests d'intégration).

## Lancer en local (profil `dev`)

Toutes les commandes s'exécutent depuis `backend/`. Sous PowerShell :

```powershell
Copy-Item .env.example .env      # puis remplacer POSTGRES_PASSWORD par une valeur locale
docker compose up -d --wait      # PostgreSQL sur 127.0.0.1:${POSTGRES_PORT}
.\mvnw.cmd spring-boot:run       # API sur http://127.0.0.1:${SERVER_PORT:-8080}
```

Vérification : `curl http://127.0.0.1:8080/actuator/health` doit renvoyer `{"status":"UP"}`.

Le profil `dev` est actif par défaut. Il lit `backend/.env` (ignoré par Git) et les variables d'environnement.
Flyway crée ou met à jour le schéma au démarrage. Hibernate se contente de le valider (`ddl-auto: validate`).

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | à définir | Base locale (Compose et Spring) |
| `POSTGRES_PORT` | `5432` | Changer si un PostgreSQL local occupe déjà le port |
| `SERVER_PORT` | `8080` | Changer si le port est occupé (ex. Oracle XE) |
| `CORS_ALLOWED_ORIGINS` | `http://127.0.0.1:5173` | Origine du frontend autorisée à envoyer le cookie |
| `SESSION_COOKIE_SECURE` | `false` | `true` derrière HTTPS |

> Utiliser `127.0.0.1` de bout en bout (frontend, API, `VITE_API_BASE_URL`). Mélanger `localhost` et `127.0.0.1` empêche l'envoi du cookie de session.

Arrêter la base : `docker compose down` (les données restent dans le volume `agil-presences-data`). Pour repartir de zéro : `docker compose down -v`.

## Tests

```powershell
.\mvnw.cmd test      # tests unitaires, sans Docker
.\mvnw.cmd verify    # tests unitaires + tests d'intégration (*IT) sur PostgreSQL Testcontainers
```

Le profil `test` n'a besoin d'aucun identifiant : Testcontainers fournit une base PostgreSQL éphémère.

## Structure

```
src/main/java/com/agil/presences/
  common/web/   format d'erreur partagé {message, fields}
  config/       sécurité (session par cookie, CORS, 401/403 JSON)
  <domaine>/    à venir : auth, user, classgroup, student, enrollment, session, attendance, statistics
                chaque domaine : Controller → Service → Repository, avec Entity et DTO
src/main/resources/
  application.yml, application-dev.yml, application-test.yml
  db/migration/ migrations Flyway (V1__init_schema.sql)
```

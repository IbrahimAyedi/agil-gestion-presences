# CampusPrésence — Référence API Backend

- **Base URL locale :** `http://127.0.0.1:8080`
- **Authentification :** Cookie de session `AGIL_SESSION` (`HttpOnly`, `SameSite=Lax`, durée 8 h). Le client doit envoyer `credentials: 'include'`.
- **Protection CSRF :** Cookie `XSRF-TOKEN` (lisible JS) + en-tête `X-XSRF-TOKEN` requis sur `POST`, `PUT`, `PATCH`, `DELETE`.
- **Format d'erreur (`ApiError`) :** `{ "message": "...", "fields"?: { "<champ>": "..." } }`.

## Endpoints techniques

| Méthode | Chemin | Accès | Réponse |
|---|---|---|---|
| `GET` | `/actuator/health` | Public | `200` `{"status":"UP"}` |
| `GET` | `/auth/csrf` | Public | `200` `{"token":"...","headerName":"X-XSRF-TOKEN","parameterName":"_csrf"}` + cookie `XSRF-TOKEN` |

## 23 opérations REST métier

| N° | Méthode | Chemin | Rôles | Corps / Paramètres | Réponse |
|---|---|---|---|---|---|
| 1 | `GET` | `/auth/session` | Authentifié | — | `200` `UserView` (`401` si non connecté) |
| 2 | `POST` | `/auth/login` | Public + CSRF | `{"email","password"}` | `200` `UserView` (`401` si invalide/inactif) |
| 3 | `POST` | `/auth/logout` | Public + CSRF | — | `204 No Content` |
| 4 | `PUT` | `/auth/password` | Authentifié + CSRF | `{"current","next"}` | `204 No Content` (`400` si actuel faux ou identique) |
| 5 | `GET` | `/users` | `ADMIN` | — | `200` `List<UserView>` |
| 6 | `POST` | `/users` | `ADMIN` + CSRF | `{"name","email","role"}` | `201` `CreatedUserView` (`temporaryPassword`, `Cache-Control: no-store`) |
| 7 | `PATCH` | `/users/{id}` | `ADMIN` + CSRF | Partiel `{"name","email","role","active"}` | `200` `UserView` (`409` dernier ADMIN / enseignant requis) |
| 8 | `GET` | `/classes` | `ADMIN`, `ENSEIGNANT` | — | `200` `List<ClassGroupView>` (filtré pour `ENSEIGNANT`) |
| 9 | `POST` | `/classes` | `ADMIN` + CSRF | `{"name","level","program","teacherIds"?}` | `201` `ClassGroupView` |
| 10 | `GET` | `/classes/{id}` | `ADMIN`, `ENSEIGNANT` (affecté) | — | `200` `ClassDetailView` |
| 11 | `PATCH` | `/classes/{id}` | `ADMIN` + CSRF | Partiel `{"name","level","program","teacherIds","archived"}` | `200` `ClassGroupView` |
| 12 | `GET` | `/students` | `ADMIN` | — | `200` `List<StudentView>` |
| 13 | `POST` | `/students` | `ADMIN` + CSRF | `{"registration","firstName","lastName","email"}` | `201` `StudentView` (`409` doublon matricule) |
| 14 | `PATCH` | `/students/{id}` | `ADMIN` + CSRF | Partiel `{"registration","firstName","lastName","email","active"}` | `200` `StudentView` |
| 15 | `GET` | `/students/{id}/history` | Authentifié (périmètre) | `?classId=` optionnel | `200` `StudentHistoryView` |
| 16 | `POST` | `/classes/{id}/enrollments` | `ADMIN` + CSRF | `{"studentId","enrolledOn"}` | `201` `EnrollmentView` (`409` inactif ou chevauchement) |
| 17 | `PATCH` | `/classes/{id}/enrollments/{enrollmentId}` | `ADMIN` + CSRF | `{"endedOn"}` | `200` `EnrollmentView` (`400` date, `409` déjà terminée) |
| 18 | `POST` | `/classes/{id}/sessions` | `ENSEIGNANT` (affecté) + CSRF | `{"subject","date","startsAt","endsAt"}` | `201` `SessionView` |
| 19 | `GET` | `/sessions/{id}` | `ADMIN`, `ENSEIGNANT` (affecté) | — | `200` `SessionView` |
| 20 | `POST` | `/sessions/{id}/transition` | `ENSEIGNANT` (titulaire) + CSRF | `{"action":"open"\|"close"}` | `200` `SessionView` (`409` si impossible/vide/incomplète) |
| 21 | `GET` | `/sessions/{id}/attendance` | `ADMIN`, `ENSEIGNANT` (affecté) | — | `200` `AttendanceSheetView` |
| 22 | `PUT` | `/sessions/{id}/attendance` | `ENSEIGNANT` (titulaire) + CSRF | `{"revision","rows":[{"studentId","status"}]}` | `200` `AttendanceSheetView` (`409` révision obsolète) |
| 23 | `GET` | `/statistics` | Authentifié (périmètre) | `?classId=` optionnel | `200` `StatisticsView` (`students` et `alertThreshold` pour `RESPONSABLE`) |

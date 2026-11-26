# Contrat provisoire pour la démonstration

Ces chemins décrivent l’adaptateur frontend et la simulation MSW. Ils sont proposés à la discussion avec le développeur backend. Le client utilise une base configurable, des réponses JSON et des erreurs avec un message et, lorsque disponible, des erreurs de champ. Le mode réel doit fournir son propre service accessible. L’adaptateur ne remplace jamais un échec réel par des fixtures.

| Capacité | Opérations proposées | Données et droits principaux |
| --- | --- | --- |
| BE-01 | GET /auth/session, POST /auth/login, POST /auth/logout | Profil courant et rôle. Les identifiants de connexion sont envoyés uniquement à la destination choisie. Habilitations et expiration contrôlées par le serveur. |
| BE-02 | GET/POST /users, PATCH /users/:id | Nom, courriel, rôle, état. Accès d’administration. |
| BE-03 | GET/POST /classes, GET/PATCH /classes/:id | Nom, niveau, filière, statut et affectations de démonstration. |
| BE-04/08 | GET/POST /students, PATCH /students/:id, GET /students/:id/history | Numéro d’inscription et identité minimale. Historique séance, classe, date et présence, selon périmètre. Filtre classId facultatif pour la lecture ciblée. |
| BE-05 | POST /classes/:id/enrollments, PATCH /classes/:id/enrollments/:enrollmentId | Étudiant connu, date d’inscription et fin éventuelle. Historique des liens conservé. |
| BE-06 | POST /classes/:id/sessions, GET /sessions/:id, POST /sessions/:id/transition | Classe, enseignant, date, horaires, matière, état. Transition contrôlée. |
| BE-07 | GET/PUT /sessions/:id/attendance | Étudiants admissibles, statut, justification éventuelle et date de saisie. L’écriture transporte une révision pour détecter les conflits. |
| BE-09 | GET /statistics, filtre classId facultatif | Volumes de séances et d’observations, ventilation des statuts, taux et projections par classe/étudiant selon les droits. |
| BE-10 | PUT /auth/password | Vérification du mot de passe actuel et changement simulé. |

Les types utilisés sont définis dans frontend/src/lib/types.ts. Les parcours réels nécessiteront un accord sur l’identité et la sécurité de session, les formats et le contrat d’erreur, l’éligibilité historique, la concurrence, les clôtures/corrections et les formules officielles. Voir [Q-01 à Q-15](../../docs/frontend/analysis/OPEN_BUSINESS_DECISIONS.md).

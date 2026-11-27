# CAMPUSPRÉSENCE — PLAN D’INTÉGRATION FRONTEND / BACKEND

**Date :** 27 novembre 2026  
**Statut :** Plan documentaire (aucun fichier `frontend/` modifié)

---

## 1. Configuration et principe général

- **Mode API réel :** Définir `VITE_MOCK_MODE=false` et `VITE_API_BASE_URL=http://127.0.0.1:8080` dans `frontend/.env.local` (non versionné).
- **Cohérence d'origine (CORS + Cookie) :** Utiliser `http://127.0.0.1:5173` pour le Frontend et `http://127.0.0.1:8080` pour le Backend (ne pas mélanger `localhost` et `127.0.0.1` sous peine de rejet du cookie `AGIL_SESSION` / `SameSite=Lax`).
- **Aucun fallback MSW :** Lorsque `demoMode === false`, `frontend/src/lib/api.ts` ne doit jamais basculer silencieusement vers les mocks.

---

## 2. Ordre des modifications Frontend à réaliser (hors périmètre actuel)

1. **Client HTTP et CSRF (`frontend/src/lib/api.ts`) :**
   - Avant toute mutation (`POST`, `PUT`, `PATCH`, `DELETE`), lire le cookie `XSRF-TOKEN` (ou appeler `GET /auth/csrf` si absent) et envoyer l'en-tête `X-XSRF-TOKEN`.
   - Conserver `credentials: 'include'` pour `AGIL_SESSION` et `XSRF-TOKEN`.
   - Après `POST /auth/login` et `POST /auth/logout`, le Backend renouvelle le jeton CSRF (`Set-Cookie: XSRF-TOKEN=...`) : relire le cookie à chaque requête mutante.
2. **Création d'utilisateur et mot de passe temporaire (`frontend/src/lib/types.ts`, `frontend/src/lib/api.ts`, `frontend/src/features/account/UsersPage.tsx`) :**
   - Ajouter le type `CreatedUser extends User { temporaryPassword: string }`.
   - Mettre à jour `api.createUser` pour retourner `CreatedUser`.
   - Afficher le `temporaryPassword` une seule fois à l'administrateur dans `UsersPage.tsx` (avec action de copie).
3. **Levée des gardes `demoMode` :**
   - `frontend/src/app/router.tsx` : retirer le flag `demo` sur `/utilisateurs` (`Permit roles={['ADMIN']}`).
   - `frontend/src/app/Layout.tsx` : afficher le lien « Utilisateurs » pour `ADMIN` sans conditionner sur `demoMode`.
   - `frontend/src/features/classes/ClassEditor.tsx` : activer la requête `api.users` et le sélecteur d'affectation enseignant sans conditionner sur `demoMode`.
   - `frontend/src/features/account/ProfileDialog.tsx` : activer le formulaire de changement de mot de passe (`PUT /auth/password`) sans conditionner sur `demoMode`.
   - `frontend/src/features/statistics/Dashboard.tsx` : afficher l'encart du seuil d'alerte (`result.data.alertThreshold !== null`) pour `RESPONSABLE` sans conditionner sur `demoMode`.

---

## 3. Séquence de démarrage et scénario de démonstration

1. Démarrer PostgreSQL 17 (`backend/compose.yaml` ou instance locale dédiée).
2. Démarrer le Backend avec le profil `dev` et les variables `APP_BOOTSTRAP_ADMIN_*` (pour initialiser un compte `ADMIN` sans secret dans le code).
3. Démarrer le Frontend (`npm run dev -- --host 127.0.0.1 --port 5173`).
4. **Scénario de vérification E2E réel :**
   - Connexion `ADMIN` -> création d'un `ENSEIGNANT` et d'un `RESPONSABLE` (récupération des mots de passe temporaires).
   - Création d'une classe -> affectation de l'enseignant -> création et inscription d'étudiants.
   - Connexion `ENSEIGNANT` -> changement de mot de passe -> création, ouverture, saisie des présences et clôture d'une séance.
   - Connexion `RESPONSABLE` -> consultation du tableau de bord `/statistiques` et de l'historique étudiant.

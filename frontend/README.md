# CampusPrésence · Gestion des présences étudiantes

Interface en français pour l’administration, l’enseignement et le suivi pédagogique, réalisée dans le cadre du module AGIL. Le dossier contient le frontend, un adaptateur API provisoire et une simulation MSW avec données entièrement fictives.

Le système visuel **Encre & Campus** utilise des variables CSS partagées dans `src/styles.css`, les SVG locaux de `public/brand/` et la police système. La feuille de présence adapte ses contrôles au tactile et distingue chaque statut par une icône et un libellé.

## Lancer la démonstration

Depuis la racine du dépôt, sous PowerShell.

```powershell
Set-Location frontend
npm.cmd ci --engine-strict
npm.cmd run dev
```

Ouvrir [l’application locale](http://127.0.0.1:5173). Sur la page de connexion, choisir **Administration**, **Enseignant** ou **Responsable pédagogique**, puis **Se connecter**. Les boutons remplissent les identifiants fictifs. Le stockage de la simulation reste dans le navigateur. Effacer les données du site pour revenir au jeu initial, y compris après un changement de mot de passe simulé.

| Rôle | Parcours de démonstration |
| --- | --- |
| ADMIN | Créer une classe et un étudiant, affecter un enseignant dans la simulation, inscrire l’étudiant puis terminer l’inscription en conservant l’historique. Consulter la gestion provisoire des comptes. |
| ENSEIGNANT | Ouvrir une classe affectée, créer et ouvrir une séance, saisir les statuts, enregistrer, rouvrir la vue et clôturer. La feuille clôturée reste en lecture seule. |
| RESPONSABLE | Consulter la synthèse, filtrer par classe, repérer les absences élevées et ouvrir un historique individuel autorisé. |

Le seuil de **20 %**, la distinction des retards et le traitement des absences justifiées relèvent de la simulation. La connexion et les changements de mot de passe de démonstration utilisent des données fictives. Les décisions métier partagées restent dans le [registre Phase 02](../docs/frontend/analysis/OPEN_BUSINESS_DECISIONS.md).

## Vérifications

```powershell
npm.cmd run typecheck
npm.cmd run lint
npm.cmd run build
npm.cmd test
$env:PLAYWRIGHT_CHANNEL = 'msedge'
npm.cmd run test:e2e
Remove-Item Env:PLAYWRIGHT_CHANNEL
```

Playwright démarre deux serveurs locaux sur les ports 4173 et 4174. La commande ci-dessus utilise Edge déjà installé. Pour un Chromium géré par Playwright, laisser `PLAYWRIGHT_CHANNEL` absent et installer le navigateur localement avec `PLAYWRIGHT_BROWSERS_PATH=0` si nécessaire.

## Préparer le raccordement

Renseigner `VITE_API_BASE_URL` dans un fichier local `.env.api.local` ou dans le terminal. Lancer `npm.cmd run dev:api` pour l’API réelle. `VITE_MOCK_MODE=false` force la désactivation de MSW. `npm.cmd run build:api` assemble cette variante avec la configuration disponible à la compilation. Une erreur d’API reste visible et ne déclenche aucun repli vers MSW.

Les chemins, les DTO et la gestion de session restent des propositions dans le [contrat provisoire](../specs/001-frontend-mvp/contracts.md). Le [suivi Spec Kit](../specs/001-frontend-mvp/tasks.md) relie ce code à la spécification.

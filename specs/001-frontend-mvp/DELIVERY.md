# Livraison du MVP frontend AGIL

**FRONTEND MVP READY pour la démonstration** · 26 novembre 2026 · feature/frontend · base 75ed5fe

La livraison couvre EF-01 à EF-08 et les douze interfaces candidates. Les classes, étudiants, inscriptions, séances, feuilles et statistiques fonctionnent dans les trois parcours autorisés. Les comptes et le changement de mot de passe sont signalés comme démonstration. La réouverture d’une feuille signifie un retour à la vue enregistrée. Une séance clôturée reste en lecture seule.

Le mandat de livraison autorise le frontend et les hypothèses de démonstration documentées dans le [cadrage produit](PRD.md) et la [spécification](spec.md). Le contrat réel, les règles partagées et la publication requièrent toujours les approbations prévues par AGENTS.md.

## Vérifications observées

| Contrôle | Résultat | Preuve |
| --- | --- | --- |
| Dépendances locales | PASS | Installation npm avec vérification engines sous Node.js 24.19.0 et npm 11.17.0. Lockfile v3. React 19.3.1, Vite 7.3.8, ESLint 10.15.0 et MSW 2.15.0. |
| TypeScript et ESLint | PASS | npm run typecheck et npm run lint sans erreur. |
| Builds Vite | PASS | Modes démonstration et API compilés. Rollup a ignoré deux annotations de commentaires du paquet Zod. |
| Démarrage du build | PASS | Aperçu Vite compilé ouvert avec Edge. Connexion, MSW, tableau de bord et graphique chargés. Vérification des vues bureau et mobile. |
| Vitest | PASS | 8/8. Taux et seuil inclusif, affectations, éligibilité, unicité, révisions, clôture, justification et rejets d’horaires. |
| Playwright 1.65.1 dans Edge | PASS | 10/10. Référentiels et inscriptions, séance complète et feuille rouverte, statistiques et historique, 403/404, expiration, isolation entre rôles, comptes et profil, mobile, mode API en échec et sauvegarde incertaine. |
| Sécurité npm et fichiers | PASS | npm audit signale 0 vulnérabilité. La vérification des chemins et des motifs de secrets n’a relevé aucun artefact privé ou généré dans la proposition. |
| API réelle approuvée | NOT VERIFIED | Le mode réel et ses erreurs ont été vérifiés avec interception de test. Aucun serveur backend approuvé n’a été raccordé. |

La revue BMAD a mobilisé quatre regards indépendants, puis les correctifs ont été revérifiés. Elle a notamment motivé l’affectation simulée d’un enseignant, le refus d’ouvrir une séance vide, le contrôle de révision, l’isolation du cache entre sessions, la protection de la saisie, la navigation clavier du menu mobile et le retour à des statistiques filtrées. En démonstration, les brouillons synthétiques sont restaurés dans l’onglet. En mode API, la saisie locale reste en mémoire et le navigateur avertit avant rechargement.

## Outillage appliqué

- **BMAD.** bmad-prd pour le cadrage et sa réconciliation, bmad-ux pour DESIGN et EXPERIENCE, bmad-architecture pour les décisions et le linter du spine, bmad-code-review pour le diff et la revue ciblée. Les workflows ont été adaptés à la livraison accélérée, avec brouillons et revue ciblée. Les ateliers, handoffs externes et workflows de build automatique ont été écartés.
- **Spec Kit.** speckit-constitution, speckit-specify, speckit-plan, speckit-tasks, speckit-analyze, speckit-implement et speckit-converge. Templates et helpers locaux utilisés, analyse des liens et de la couverture, implémentation et convergence selon [tasks.md](tasks.md). Les hooks Git et le pipeline automatique sont restés inactifs.
- **Références techniques.** Le code des primitives UI suit la configuration source de shadcn/ui et le service worker vient de la CLI MSW. [shadcn/ui pour Vite](https://ui.shadcn.com/docs/installation/vite), [démarrage MSW](https://mswjs.io/api/setup-worker/)

## Limites et raccordement

Le seuil de 20 %, la ventilation des retards et des justifications, les droits et les conventions de clôture sont propres aux fixtures. La saisie de motifs, l’annulation de séance, les corrections exceptionnelles et la réouverture d’une séance clôturée restent à arbitrer. Les quinze points demeurent dans le [registre Phase 02](../../docs/frontend/analysis/OPEN_BUSINESS_DECISIONS.md). Le [contrat provisoire](contracts.md) décrit les routes et DTO soumis à discussion. Voir les commandes de démarrage et de test dans le [README frontend](../../frontend/README.md).

## Édition CampusPrésence · Encre & Campus 2.0

Le mandat de transformation approuve l’identité, la refonte visuelle et les ajustements d’ergonomie du frontend. La réalisation reprend les parcours d’[EXPERIENCE.md](EXPERIENCE.md) et le périmètre de [spec.md](spec.md). La confirmation du marquage collectif est une protection d’interface. Elle conserve le résultat de l’action et exige toujours l’enregistrement de la feuille. Le seuil de 20 % reste provisoire.

Les captures de contrôle sont stockées localement dans `frontend/playwright-report/campus/`. Les six dimensions demandées ont été contrôlées sur la feuille. Sur le tableau de bord enseignant, le raccourci vers une feuille ouverte repose sur les séances récentes. Les feuilles plus anciennes restent accessibles par leur classe.

La dernière passe locale est **PASS** pour TypeScript, ESLint, le build de démonstration, Vitest (8/8) et Playwright dans Edge (12/12). Le scénario d’expiration a détecté un partage de cache entre les nouveaux indicateurs du tableau de bord et les référentiels. Des clés de requête distinctes préservent la vérification d’accès à l’ouverture du référentiel. Les deux annotations Rollup du paquet Zod demeurent des avertissements de build.

Les 22 captures couvrent les vues représentatives sur ordinateur, tablette et mobile. Les contrastes calculés des quatre états de présence vont de 5,24:1 à 6,92:1. L’intégration à un backend réel et l’audit WCAG complet restent **NOT VERIFIED**. La passe finale s’est terminée après 18 h 30, heure de Tunis.

### Fichiers de la transformation

| État | Chemins |
| --- | --- |
| Modifiés | `frontend/README.md`, `frontend/index.html`, `frontend/e2e/mvp.spec.ts` |
| Modifiés | `frontend/src/app/Layout.tsx`, `frontend/src/app/router.tsx`, `frontend/src/main.tsx`, `frontend/src/styles.css` |
| Modifiés | `frontend/src/features/account/ProfileDialog.tsx`, `frontend/src/features/auth/Login.tsx` |
| Modifiés | `frontend/src/features/sessions/AttendanceEditor.tsx`, `frontend/src/features/sessions/SessionList.tsx`, `frontend/src/features/sessions/SessionPage.tsx` |
| Modifiés | `frontend/src/features/statistics/Dashboard.tsx`, `frontend/src/features/statistics/StatPanels.tsx` |
| Modifiés | `frontend/src/ui/forms.tsx`, `frontend/src/ui/states.tsx`, `specs/001-frontend-mvp/DELIVERY.md` |
| Créés | `frontend/src/ui/BrandLogo.tsx`, `frontend/public/brand/logo.svg`, `frontend/public/brand/logo-light.svg`, `frontend/public/brand/logo-dark.svg`, `frontend/public/brand/icon.svg`, `frontend/public/brand/favicon.svg`, `frontend/public/brand/campus-architecture.svg` |

## Fichiers proposés pour la première publication

**79 chemins proposés.** La liste inclut les documents de gouvernance et d’analyse auxquels la livraison renvoie ainsi que les actifs de marque CampusPrésence. Les profils BMAD, le pointeur local Spec Kit, les fichiers de configuration privée, les caches, les dépendances, les captures et les sorties de test ou de build restent exclus. L’index Git est vide.

```text
.gitignore
.specify/memory/constitution.md
AGENTS.md
docs/frontend/ENVIRONMENT_SETUP.md
docs/frontend/analysis/BACKEND_DEPENDENCIES.md
docs/frontend/analysis/FRONTEND_FUNCTIONAL_ANALYSIS.md
docs/frontend/analysis/INTERFACE_INVENTORY.md
docs/frontend/analysis/OPEN_BUSINESS_DECISIONS.md
docs/frontend/analysis/REQUIREMENTS_TRACEABILITY_MATRIX.md
frontend/.env.example
frontend/.gitignore
frontend/README.md
frontend/components.json
frontend/e2e/mvp.spec.ts
frontend/eslint.config.js
frontend/index.html
frontend/package-lock.json
frontend/package.json
frontend/playwright.config.ts
frontend/public/brand/campus-architecture.svg
frontend/public/brand/campus-presence-brand.png
frontend/public/brand/favicon.svg
frontend/public/brand/icon.svg
frontend/public/brand/logo-dark.svg
frontend/public/brand/logo-light.svg
frontend/public/brand/logo.svg
frontend/public/mockServiceWorker.js
frontend/src/app/Layout.tsx
frontend/src/app/auth.tsx
frontend/src/app/router.tsx
frontend/src/features/account/ProfileDialog.tsx
frontend/src/features/account/UsersPage.tsx
frontend/src/features/auth/Login.tsx
frontend/src/features/classes/ClassDetailPage.tsx
frontend/src/features/classes/ClassEditor.tsx
frontend/src/features/classes/ClassList.tsx
frontend/src/features/classes/EnrollmentForms.tsx
frontend/src/features/sessions/AttendanceEditor.tsx
frontend/src/features/sessions/SessionList.tsx
frontend/src/features/sessions/SessionPage.tsx
frontend/src/features/statistics/Dashboard.tsx
frontend/src/features/statistics/StatPanels.tsx
frontend/src/features/statistics/StatisticsPage.tsx
frontend/src/features/students/StudentEditor.tsx
frontend/src/features/students/StudentHistoryPage.tsx
frontend/src/features/students/StudentList.tsx
frontend/src/lib/api.ts
frontend/src/lib/config.ts
frontend/src/lib/demo-draft.ts
frontend/src/lib/queries.ts
frontend/src/lib/schemas.ts
frontend/src/lib/types.ts
frontend/src/lib/utils.ts
frontend/src/main.tsx
frontend/src/mocks/browser.ts
frontend/src/mocks/data.ts
frontend/src/mocks/demo-accounts.ts
frontend/src/mocks/domain.test.ts
frontend/src/mocks/domain.ts
frontend/src/mocks/handlers.ts
frontend/src/styles.css
frontend/src/ui/BrandLogo.tsx
frontend/src/ui/button.tsx
frontend/src/ui/confirm.tsx
frontend/src/ui/dialog.tsx
frontend/src/ui/forms.tsx
frontend/src/ui/presentation.tsx
frontend/src/ui/states.tsx
frontend/tsconfig.json
frontend/vite.config.ts
specs/001-frontend-mvp/ARCHITECTURE-SPINE.md
specs/001-frontend-mvp/DELIVERY.md
specs/001-frontend-mvp/DESIGN.md
specs/001-frontend-mvp/EXPERIENCE.md
specs/001-frontend-mvp/PRD.md
specs/001-frontend-mvp/contracts.md
specs/001-frontend-mvp/plan.md
specs/001-frontend-mvp/spec.md
specs/001-frontend-mvp/tasks.md
```

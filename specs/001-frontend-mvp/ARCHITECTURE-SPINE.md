---
name: AGIL frontend MVP
type: architecture-spine
purpose: build-substrate
altitude: feature
paradigm: SPA React par fonctionnalités
scope: frontend de démonstration
status: draft
created: 2026-11-26
updated: 2026-11-26
sources: [PRD.md, spec.md]
companions: [plan.md, contracts.md]
---

# Architecture frontend AGIL

## Design Paradigm

SPA React. app compose le routeur, la session et le shell. features regroupe les parcours, ui les contrôles réutilisables, lib le contrat et le transport, mocks la simulation et ses décisions provisoires.

## Invariants & Rules

### AD-1 — Transport unique

- **Binds:** toutes les lectures et écritures.
- **Prevents:** la dépendance de l’interface au stockage de démonstration.
- **Rule:** les vues appellent l’adaptateur via TanStack Query. Le mode démonstration attend le démarrage de MSW. Le mode réel utilise sa propre base, ne démarre pas MSW et affiche ses propres erreurs.

### AD-2 — Autorité de la séance et des taux

- **Binds:** EF-04 à EF-08.
- **Prevents:** les états contradictoires entre vues.
- **Rule:** la réponse de l’adaptateur détermine la feuille, les transitions et les agrégats. La simulation conserve la liste éligible de la séance, vérifie sa révision et bloque les écritures ordinaires après clôture.

### AD-3 — Séparation des accès

- **Binds:** authentification, liens directs, droits de lecture et d’écriture.
- **Prevents:** l’exposition de données d’un autre rôle ou périmètre.
- **Rule:** la navigation reflète l’identité et le périmètre confirmés. Annuler les lectures et isoler le cache protégé à la déconnexion, à l’expiration et au changement d’identité. Le mock contrôle chaque opération, comme devra le faire le serveur réel.

## Deferred

Q-01 à Q-15 restent ouverts pour l’intégration réelle. Contrat, règles partagées, politique de sécurité et déploiement sont à valider par les responsables concernés.

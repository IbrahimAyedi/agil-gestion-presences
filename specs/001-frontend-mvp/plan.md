# Plan de livraison frontend

La pile autorisée est React, TypeScript, Vite, Tailwind CSS, shadcn/ui, React Router, TanStack Query, React Hook Form, Zod, Recharts, Lucide React, MSW, Vitest et Playwright. Le lockfile fixe les versions installées. Node.js 24.19.0 est le poste de référence.

1. Configurer frontend/ et livrer le shell, la session, les gardes et l’adaptateur.
2. Relier les référentiels, inscriptions et comptes simulés aux opérations de l’adaptateur.
3. Relier les séances, la feuille et sa clôture. Vérifier la persistance de la simulation.
4. Consommer les historiques et agrégats par rôle. Vérifier la navigation et les états de lecture.
5. Valider types, lint, build, tests unitaires et scénarios Playwright. Consigner les écarts.

Les contraintes vivent dans la [constitution](../../.specify/memory/constitution.md), la [spécification](spec.md) et les [décisions d’architecture](ARCHITECTURE-SPINE.md). Le [contrat provisoire](contracts.md) documente les opérations de l’adaptateur et les points de reprise avec le développeur backend. Le [suivi des tâches](tasks.md) indique l’état observé.

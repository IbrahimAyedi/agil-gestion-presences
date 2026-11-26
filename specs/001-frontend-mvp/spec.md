---
title: MVP frontend de démonstration
baseline_commit: 75ed5fe
context: [PRD.md, DESIGN.md, EXPERIENCE.md, ARCHITECTURE-SPINE.md, contracts.md]
---

# Spécification du MVP frontend

**Branche de travail** feature/frontend · **Périmètre autorisé** démonstration frontend du 26 novembre 2026

| Exigence | Vues | Résultat attendu |
| --- | --- | --- |
| EF-01 | UI-04/05 | L’ADMIN crée, modifie, archive et consulte des classes. L’enseignant voit uniquement ses classes affectées. |
| EF-02 | UI-06 | L’ADMIN crée, consulte, modifie et désactive un étudiant. Un numéro dupliqué est rejeté. |
| EF-03 | UI-05 | L’ADMIN inscrit un étudiant existant, termine une inscription et retrouve son historique. |
| EF-04 | UI-08/09 | L’enseignant crée une séance dans son périmètre et suit son ouverture et sa clôture. |
| EF-05 | UI-10 | L’enseignant enregistre les statuts sans doublon. Une feuille incomplète bloque la clôture et une feuille clôturée reste en lecture seule ordinaire. |
| EF-06 | UI-07/09/10 | Le lecteur autorisé retrouve l’historique individuel et la feuille de séance, y compris après retour à la vue. |
| EF-07 | UI-11 | Le responsable voit les taux de présence et d’absence, la ventilation et les étudiants à risque. |
| EF-08 | UI-02 | Les rôles accèdent à une synthèse dans leur périmètre et distinguent les taux indisponibles. |
| Transverse | UI-01/03/12 | Connexion de démonstration, navigation par rôle, comptes et changement de mot de passe simulés, 403/404 et reprise après expiration. |

## Hypothèses de démonstration

Les statuts PRESENT, ABSENT et RETARD restent distincts. Les absences justifiées des données synthétiques sont ventilées et restent incluses dans le total des absences du mock. Le calcul simule les séances closes pertinentes par étudiant et un seuil inclusif provisoire de 20 %. L’historique des inscriptions est conservé. Les droits enseignants sont limités aux classes affectées, sans compte étudiant. Les décisions partagées restent dans [Q-01 à Q-15](../../docs/frontend/analysis/OPEN_BUSINESS_DECISIONS.md).

L’archivage, l’affectation d’un enseignant, la fin d’inscription, l’administration des comptes et le changement de mot de passe relèvent de la démonstration. L’ouverture et la clôture exigent au moins un étudiant admissible dans le mock. Rouvrir la vue permet de relire la feuille enregistrée. La correction ou la réouverture d’une séance clôturée reste soumise à Q-06.

## Critères de succès

Les trois parcours de [démonstration](EXPERIENCE.md) fonctionnent en navigateur. Vérifier le clavier et les libellés, la navigation mobile et les tableaux, la recherche et les filtres, le rejet de validation, les soumissions répétées et le départ avec une saisie de présence locale. L’application distingue le chargement, l’absence de données, la navigation interdite et l’échec réel. La validation du contrat réel et la publication restent soumises à approbation.

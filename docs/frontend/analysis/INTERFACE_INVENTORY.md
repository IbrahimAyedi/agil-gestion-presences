# Inventaire fonctionnel des interfaces

**Brouillon soumis à approbation humaine** · Gestionnaire de présence des étudiants · AGIL 2026–2027

L’inventaire conserve les **12 identifiants proposés**. Le découpage candidat comprend **5 pages du parcours principal, 1 page conditionnelle, 5 vues contextuelles et 1 dialogue conditionnel**. Une vue contextuelle peut disposer d’un accès direct autorisé sans imposer une page autonome. Les priorités décrivent la contribution au périmètre, sans fixer les dates des incréments. MD et PDF désignent les deux sources définies dans l’[analyse fonctionnelle](FRONTEND_FUNCTIONAL_ANALYSIS.md).

| Proposition | Justification et incidence |
| --- | --- |
| UI-06 / UI-07 | Garder le référentiel étudiant et son historique distincts. L’historique reste une vue de détail et peut relever d’une permission différente de la gestion du référentiel. |
| UI-08 / UI-09 / UI-10 | Depuis la classe, regrouper la liste, le contexte d’une séance et sa feuille. La même feuille adresse la saisie et la lecture demandée par EF-06. |
| UI-02 / UI-11 | La synthèse et le détail répondent respectivement à EF-08 et EF-07. Une page commune peut porter ces deux niveaux en conservant des critères distincts. |
| UI-03 / UI-12 | Conserver les deux candidats pour décision. Les sources évoquent l’administration des comptes et le changement de mot de passe sans prescrire ces interfaces dans EF-01 à EF-08. |
| Éléments transverses | Navigation par rôle, champs réutilisables, formulaires de confirmation, messages de chargement, absence de données, erreurs, échec d’autorisation, session expirée et protection des saisies. Ces éléments font partie des vues concernées. |

## Pages du parcours principal

### UI-01 — Authentification

- **Objectif et acteurs.** Donner aux personnes disposant d’un compte un accès à leur périmètre. ADMIN, ENSEIGNANT, RESPONSABLE. Étudiant hors parcours identifié à ce stade.
- **Source.** MD §5/11/12, PDF p. 2/7. Exigence non fonctionnelle de sécurité, préalable aux EF.
- **Données, actions et champs.** Saisir l’identifiant autorisé et le mot de passe. Le format de l’identifiant est à confirmer, l’adresse électronique figurant dans l’UML. Afficher un retour de connexion et ouvrir une entrée autorisée. La déconnexion relève de la navigation commune.
- **Contraintes et droits.** Aucune donnée de présence avant authentification. Rejet sans indication sur l’existence d’un compte. Ne pas conserver ni journaliser les secrets saisis.
- **Navigation et dépendances.** Point d’entrée de l’application ou reprise après expiration. Sortie vers une vue autorisée, dont UI-02 si permise. BE-01.
- **États.** Chargement pendant la vérification, sans double soumission. Vide si les champs n’ont pas été saisis. Erreur de saisie, connexion refusée, service indisponible ou session expirée avec un chemin de reprise.
- **Critère et priorité.** CA-S01. **MVP**, brouillon à valider pour le mode d’accès (Q-10/Q-11).

### UI-02 — Tableau de bord

- **Objectif et acteurs.** Donner une synthèse du périmètre autorisé. RESPONSABLE en premier lieu. Accès et périmètre ADMIN/ENSEIGNANT à confirmer.
- **Source.** EF-08, en lien avec EF-07/RM-08. MD §4/6/7/10, PDF p. 2–3/5/7.
- **Données, actions et champs.** Consulter les séances comptabilisées, présences, absences et taux associés. Identifier le périmètre et passer au détail UI-11. Les éventuels sélecteurs classe/période dépendent de Q-03/Q-15. Aucun formulaire d’écriture.
- **Contraintes et droits.** Afficher les indicateurs calculés dans le périmètre serveur. Les nombres et les taux doivent renvoyer à des populations comparables. Informations nominatives réservées aux vues et droits approuvés.
- **Navigation et dépendances.** Depuis UI-01 ou la navigation authentifiée, vers UI-11 ou une vue autorisée. BE-01, BE-09.
- **États.** Chargement jusqu’à obtention des indicateurs. Vide si aucune séance n’est comptabilisée, avec taux non calculable identifié. Erreur de lecture distincte du zéro, avec possibilité de réessayer. Refus sans affichage de données résiduelles.
- **Critères et priorité.** CA-08A et CA-08B. **MVP**, brouillon avec périmètre et formules à valider (Q-01 à Q-04, Q-07/Q-09/Q-15).

### UI-04 — Gestion des classes

- **Objectif et acteurs.** Constituer et consulter les groupes pédagogiques. ADMIN pour la gestion selon les sources, ENSEIGNANT pour les classes autorisées.
- **Source.** EF-01, MD §3/4/7/10, PDF p. 2/5/6.
- **Données, actions et champs.** Lister les classes visibles avec nom, niveau et filière. Ouvrir le détail. Sous autorisation, créer ou modifier via un formulaire avec ces champs. Exposer l’archivage si retenu.
- **Contraintes et droits.** L’enseignant ne dispose que des lectures autorisées dans cette proposition. Les règles d’archivage et les validations du référentiel relèvent du serveur. Aucun effacement définitif inféré.
- **Navigation et dépendances.** Depuis la navigation authentifiée, vers UI-05 ou retour à la liste après confirmation du formulaire. BE-01, BE-03.
- **États.** Chargement de la liste et attente d’enregistrement. Vide si aucune classe accessible, avec création proposée aux rôles habilités. Erreur sur liste, champ, conflit d’état ou droit, en conservant les valeurs réutilisables.
- **Critères et priorité.** CA-01A et CA-01B. **MVP**, brouillon. Archivage conditionnel et droits à confirmer (Q-08/Q-12).

### UI-05 — Détail d’une classe et inscriptions

- **Objectif et acteurs.** Consulter la classe et ses inscrits, puis rattacher un étudiant connu si autorisé. ADMIN candidat pour la gestion, ENSEIGNANT pour la consultation de son périmètre.
- **Source.** EF-01, EF-03, RM-02. MD §3/4/6/7/10, PDF p. 2–3/5–6.
- **Données, actions et champs.** Afficher le contexte de la classe et les inscrits autorisés. Présenter l’état et, si nécessaire, la date du lien. Proposer un formulaire de rattachement avec classe déjà sélectionnée et recherche/sélection d’un étudiant connu. La date et le statut se saisissent seulement si la règle les confie à l’utilisateur.
- **Contraintes et droits.** Les deux références doivent exister. Validation des actions, de l’éligibilité et de l’état de l’inscription par le serveur. Dissocier lecture, modification d’inscription et consultation de l’historique. Transfert et inactivation explicites uniquement après arbitrage.
- **Navigation et dépendances.** Depuis UI-04. Vers UI-06 pour ajouter un étudiant si autorisé, UI-07 pour le détail accessible, ou UI-08 pour les séances. BE-01, BE-03, BE-04, BE-05.
- **États.** Chargement du détail ou du formulaire. Vide si aucun inscrit, sans masquer le contexte de classe. Erreur de référence, lien concurrent, reprise après refus ou échec de recherche.
- **Critères et priorité.** CA-01A, CA-03A et CA-03B. **MVP**, brouillon avec rôle de gestion et états à valider (Q-05/Q-08/Q-12/Q-13).

### UI-06 — Gestion des étudiants

- **Objectif et acteurs.** Maintenir le référentiel étudiant. ADMIN candidat pour la gestion, à valider avec l’équipe.
- **Source.** EF-02, RM-01. MD §4/6/7/10, PDF p. 2–3/5–6.
- **Données, actions et champs.** Lister et consulter les étudiants autorisés. Ajouter, modifier et désactiver. Formulaire avec numéro d’inscription, nom, prénom et courriel si son usage est confirmé. Indiquer l’état de désactivation selon les informations serveur.
- **Contraintes et droits.** Unicité serveur du numéro d’inscription. Restreindre le courriel et les champs nominatifs aux usages autorisés. Clarifier les effets de la désactivation sur les inscriptions et les historiques.
- **Navigation et dépendances.** Depuis une entrée de gestion ou UI-05 si autorisée. Vers UI-07 si le droit de détail est confirmé, ou retour au contexte classe. BE-01, BE-04.
- **États.** Chargement du référentiel et attente d’écriture. Vide en l’absence d’étudiants visibles. Erreur de validation ou d’unicité au champ concerné, données périmées, rejet d’accès ou service indisponible.
- **Critères et priorité.** CA-02A et CA-02B. **MVP**, brouillon avec responsabilité et règles de désactivation à valider (Q-12/Q-13).

## Page conditionnelle

### UI-03 — Gestion des utilisateurs

- **Objectif et acteurs.** Administrer les accès applicatifs si une gestion intégrée est retenue. ADMIN sous réserve de validation.
- **Source.** MD §3/5/7 et PDF p. 2/5. Besoin de rôle et administration des accès, hors EF numérotées.
- **Données, actions et champs.** Lister les comptes et rôles autorisés, puis réaliser les opérations approuvées. Un éventuel formulaire reprend nom, prénom, courriel et rôle selon la politique de compte convenue.
- **Contraintes et droits.** Un contrôle serveur s’applique à chaque action d’administration et à l’attribution de rôles. Les secrets d’accès et les hashes sont exclus des données affichées. Le provisionnement et les changements de rôle doivent être définis.
- **Navigation et dépendances.** Entrée d’administration uniquement pour un rôle autorisé. Retour à la liste ou à une vue autorisée. BE-01, BE-02.
- **États.** Chargement de la liste ou de la confirmation. Vide si aucun compte correspondant au périmètre. Erreur de validation, conflit de compte, refus ou service indisponible.
- **Critère et priorité.** CA-U01. **Conditionnelle**, brouillon à arbitrer (Q-11).

## Vues contextuelles

### UI-07 — Détail étudiant et historique des présences

- **Objectif et acteurs.** Consulter l’historique individuel. RESPONSABLE candidat pour le détail nominatif, ADMIN et ENSEIGNANT selon les périmètres de lecture à approuver.
- **Source.** EF-06, EF-07 si taux individuel exposé, RM-08. MD §4/6/7/11, PDF p. 2–3/5/7.
- **Données, actions et champs.** Afficher l’identification minimale autorisée, puis l’historique avec date, séance, contexte de classe et statut. Autoriser la consultation du taux en contexte si validée. Aucun formulaire de modification. Les filtres éventuels dépendent du périmètre.
- **Contraintes et droits.** Le droit de consulter le référentiel ou de saisir une séance n’accorde pas à lui seul le droit de voir l’historique complet. L’accès aux justifications est distinct. L’affichage historique doit respecter les transferts et la portée temporelle approuvée.
- **Navigation et dépendances.** Depuis UI-05, UI-06 ou UI-11 selon le droit, retour au contexte d’origine. BE-01, BE-08 et BE-09 si un taux est présenté.
- **États.** Chargement de l’historique. Vide si aucune présence accessible, avec distinction éventuelle d’un taux non calculable. Erreur de lecture ou refus sans divulgation.
- **Critères et priorité.** CA-06A et, si affiché, CA-07A. **MVP fonctionnel**, brouillon. Le backlog source permet un incrément ultérieur pour l’historique. Droits à approuver (Q-02/Q-05/Q-08/Q-15).

### UI-08 — Gestion des séances

- **Objectif et acteurs.** Consulter et planifier les séances d’une classe. ENSEIGNANT dans le périmètre approuvé.
- **Source.** EF-04, RM-03, RM-06. MD §3/4/6/7/10/11, PDF p. 2–3/5–7.
- **Données, actions et champs.** Afficher les séances de la classe avec date, horaires, matière, enseignant et état. Formulaire de création avec classe issue du contexte, date, heure de début, heure de fin, matière et enseignant sélectionnable ou fourni selon la décision.
- **Contraintes et droits.** Une séance concerne une classe et un enseignant. Valider les références, le périmètre et les conditions temporelles côté serveur. La saisie ne présume ni de l’affectation d’un autre enseignant ni de la possibilité d’annuler.
- **Navigation et dépendances.** Section de UI-05. Vers UI-09 ou retour au contexte de classe. BE-01, BE-03, BE-06.
- **États.** Chargement de la liste ou de l’enregistrement. Vide si aucune séance, avec création si autorisée. Erreur de champ, de référence, d’autorisation ou d’état, avec reprise du formulaire.
- **Critères et priorité.** CA-04A et CA-04B pour l’affichage de l’état et le renvoi vers les actions. **MVP**, brouillon (Q-07/Q-08/Q-14).

### UI-09 — Détail de séance

- **Objectif et acteurs.** Identifier la séance, ses droits et sa feuille. ENSEIGNANT pour les séances accessibles. Autres lecteurs éventuels à confirmer.
- **Source.** EF-04, EF-06, RM-06, RM-07. MD §4/6/7/11, PDF p. 2–3/5/7.
- **Données, actions et champs.** Afficher classe, matière, enseignant, date, horaires, état et accès à la feuille. Proposer l’ouverture et la clôture si autorisées. Confirmation d’une transition si nécessaire, sans formulaire de gestion supplémentaire. L’annulation reste à définir.
- **Contraintes et droits.** Le serveur décide des transitions et de leur effet sur les saisies. La clôture empêche l’édition ordinaire. Utiliser la même feuille UI-10 pour lire les statuts.
- **Navigation et dépendances.** Depuis UI-08. Vers UI-10 ou retour à la liste de séances. BE-01, BE-06, BE-07.
- **États.** Chargement de la séance et transition en cours. Vide pour la feuille non renseignée, avec en-tête de séance disponible. Erreur d’accès, séance indisponible, état modifié pendant l’action ou clôture refusée.
- **Critères et priorité.** CA-04B, CA-05C et CA-06B. **MVP**, brouillon avec transitions, clôture et droits à confirmer (Q-06 à Q-09/Q-14).

### UI-10 — Feuille de présence

- **Objectif et acteurs.** Saisir et relire les présences de la séance. ENSEIGNANT pour la saisie autorisée, lecteurs supplémentaires à valider.
- **Source.** EF-05, EF-06, RM-04 à RM-07. MD §4–7/10–12, PDF p. 2–3/5/7.
- **Données, actions et champs.** Afficher le contexte de séance et les étudiants concernés. Par étudiant, présenter le statut enregistré ou l’absence de statut. Choisir présent, absent ou en retard. Enregistrer, relire la confirmation et consulter la date d’enregistrement si permise. Le motif de justification et la correction exceptionnelle sont conditionnels.
- **Contraintes et droits.** Étudiant éligible et un enregistrement par couple séance–étudiant. L’absence de saisie reste distincte du statut absent. Édition uniquement si autorisée par le serveur et l’état. La clôture bascule la feuille vers la lecture ordinaire.
- **Navigation et dépendances.** Depuis UI-09, retour au détail ou à la liste après gestion des modifications locales. BE-01, BE-06, BE-07.
- **États.** Chargement des lignes, sauvegarde en cours et confirmation. Vide si aucun étudiant éligible, distinct d’une feuille à renseigner. Erreur sur ligne, conflit, droit perdu ou réponse incertaine. Relire avant de renvoyer et protéger les saisies non enregistrées.
- **Critères et priorité.** CA-05A, CA-05B, CA-05C et CA-06B. **MVP**, brouillon avec conventions de saisie à arrêter (Q-01/Q-02/Q-06 à Q-09/Q-14).

### UI-11 — Statistiques et étudiants à risque

- **Objectif et acteurs.** Analyser les indicateurs d’une classe et repérer les absences élevées. RESPONSABLE. Autres droits à confirmer.
- **Source.** EF-07, en complément d’EF-08, RM-08. MD §3/4/6/10/11/13, PDF p. 2–3/7–8.
- **Données, actions et champs.** Afficher les taux de présence et d’absence, les effectifs ou comptes nécessaires à la lecture et le périmètre. Sélection de classe, période si confirmée et accès éventuel au détail individuel. Le repérage automatique dépend d’un seuil et d’un périmètre nominatif approuvés.
- **Contraintes et droits.** Pourcentages et éventuelle qualification de risque proviennent de la convention validée. Respecter la visibilité par classe et par étudiant. L’affichage de chiffres agrégés et le détail individuel relèvent de droits distincts.
- **Navigation et dépendances.** Depuis UI-02. Vers UI-07 si autorisé, ou retour à la synthèse. BE-01, BE-03, BE-09.
- **États.** Chargement des indicateurs. Vide si aucune donnée comptabilisable, avec taux non calculable distinct de 0 %. Erreur de calcul indisponible, de lecture ou d’accès, sans réemploi d’indicateurs d’un autre périmètre.
- **Critères et priorité.** CA-07A et CA-07B. **MVP** pour les taux et indicateurs. Repérage automatique **conditionnel**. Brouillon soumis à Q-01 à Q-05, Q-07/Q-09/Q-15.

## Dialogue conditionnel

### UI-12 — Profil et changement de mot de passe

- **Objectif et acteurs.** Consulter les informations du compte courant et changer son mot de passe si le libre-service est retenu. ADMIN, ENSEIGNANT et RESPONSABLE pour leur propre compte.
- **Source.** MD §5/7/12, PDF p. 2/5/7. Opération UML et sécurité des comptes, hors EF numérotées.
- **Données, actions et champs.** Afficher l’identité et le rôle strictement nécessaires. Le formulaire conditionnel recueille le nouveau mot de passe et les éléments de vérification requis par la politique approuvée. Une éventuelle confirmation de saisie reste un contrôle frontend.
- **Contraintes et droits.** Limiter la portée au compte authentifié. Le serveur applique la politique de changement et gère la session résultante. Aucun hash ni secret renvoyé au frontend.
- **Navigation et dépendances.** Depuis le menu du compte, retour au contexte précédent ou UI-01 si la session doit être renouvelée. BE-01, BE-10.
- **États.** Chargement du profil ou envoi. Vide si le profil n’est pas disponible dans la session, avec reprise appropriée. Erreur de validation, contrôle d’identité non satisfait, session expirée ou service indisponible. Purger les champs secrets à la sortie.
- **Critère et priorité.** CA-U02. **Conditionnelle**, brouillon à arbitrer (Q-11).

Les critères identifiés renvoient à la [matrice de traçabilité](REQUIREMENTS_TRACEABILITY_MATRIX.md). Les capacités BE et la répartition des validations figurent dans les [dépendances backend](BACKEND_DEPENDENCIES.md).

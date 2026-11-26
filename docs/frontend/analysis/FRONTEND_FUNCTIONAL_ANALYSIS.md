# Analyse fonctionnelle frontend

**Brouillon soumis à approbation humaine** · Gestionnaire de présence des étudiants · AGIL 2026–2027

L’application doit permettre à un institut de remplacer le suivi papier des présences par un parcours traçable. Les objectifs du sujet sont de gérer les classes et les étudiants, d’enregistrer les présences et absences, de calculer les taux et d’afficher une synthèse. Le parcours proposé relie la préparation des classes et des inscriptions, la saisie par séance et la consultation pédagogique.

## Sources et niveau de validation

| Repère | Pièce consultée | Utilisation |
| --- | --- | --- |
| MD | Session_et_cadrage_projet_presence (1).md | §1 et §3–7 pour le besoin, les acteurs, les exigences et le modèle. §10–13 pour le backlog, les tests et les questions ouvertes. |
| PDF | Dossier_complet_projet_gestion_presences (1).pdf | p. 2–3 pour le besoin, les EF, les exigences non fonctionnelles et les RM. p. 4–5 pour l’UML et les multiplicités. p. 6–8 pour le backlog, les tests et les arbitrages. |

Les deux pièces constituent la base documentaire de cette analyse. Elles présentent leurs rôles détaillés, leurs règles métier et leur conception comme des propositions à valider. Les EF-01 à EF-08 sont **explicites dans le cadrage**. Les regroupements d’interfaces, les permissions détaillées et les critères rédigés ci-dessous sont **proposés**. Les questions ouvertes ont des identifiants Q-01 à Q-15. Cette phase ne constate aucune fonctionnalité implémentée ni nouvelle approbation métier.

### Vérification BMAD du cadrage existant

- **Objectif et utilisateurs identifiables.** L’enseignant sort de la feuille papier et le responsable recherche les absences élevées. L’administration des référentiels prépare ces parcours. Ces usages figurent dans MD, lignes 12–23 et 37–45, et PDF p. 2.
- **Succès observable.** Les MVP-1 à MVP-7 et les tests source permettent de vérifier un flux classe → étudiant → inscription → séance → feuille → indicateurs. Les cas interdits et les absences de données font partie de la validation (MD, lignes 335–380 et PDF p. 6–7). [Matrice de traçabilité](REQUIREMENTS_TRACEABILITY_MATRIX.md)
- **Périmètre à confirmer.** L’administration des utilisateurs apparaît dans la description de l’acteur (MD, lignes 37–45). Le backlog ne prescrit pas d’écran dédié (MD, lignes 335–352). Le modèle mentionne la justification et le changement de mot de passe, avec des processus applicatifs à définir (MD, lignes 123–157 et PDF p. 5). Les critères de succès relatifs aux taux, aux alertes et aux corrections restent conditionnés aux arbitrages. [Décisions ouvertes](OPEN_BUSINESS_DECISIONS.md)

## Acteurs et permissions

Les trois rôles sont cités dans MD §3 et PDF p. 2 comme rôles proposés. Les actions dans ce tableau constituent des périmètres candidats. Chaque lecture directe et chaque écriture nécessitent un contrôle côté serveur.

| Acteur | Objectif et responsabilité | Interfaces nécessaires ou candidates | Actions et visibilité proposées | Restrictions et questions ouvertes |
| --- | --- | --- | --- | --- |
| **ADMIN** | Préparer les référentiels et, si confirmé, administrer les accès. | UI-01, UI-04, UI-05 et UI-06. UI-03 et UI-12 conditionnelles. Accès à UI-07 à confirmer. | Gérer les classes. L’affectation de la gestion des étudiants et des inscriptions à ce rôle est une hypothèse de répartition. Consulter les données nécessaires à ces opérations. | Ses droits sur les présences, corrections, statistiques et historiques nécessitent une décision distincte. Préciser comptes, rôles, archivage et désactivation (Q-06, Q-11 à Q-13, Q-15). |
| **ENSEIGNANT** | Organiser les séances de son périmètre et renseigner la feuille. | UI-01, UI-04 et UI-05, puis UI-08 à UI-10. UI-07 et UI-12 conditionnelles pour ce rôle. | Consulter les classes, étudiants inscrits et séances autorisés. Créer une séance, l’ouvrir et saisir les statuts dans le parcours décrit par les sources. La clôture et sa délégation sont à préciser. | Ne pas déduire les droits d’une simple présence dans une liste ou d’un identifiant. Arbitrer la notion de « ses classes », la lecture des séances d’autrui, les accès à l’historique et les transitions (Q-06, Q-08, Q-09, Q-14). |
| **RESPONSABLE** | Consulter les indicateurs et repérer les absences élevées. | UI-01, UI-02 et UI-11. UI-07 et UI-12 conditionnelles. | Lire les synthèses et indicateurs autorisés, puis détailler par classe ou étudiant selon les droits confirmés. | Les classes visibles, le détail nominatif, le champ du tableau de bord et un éventuel pouvoir de correction sont à arbitrer. Les sources documentent un besoin de consultation (Q-04, Q-06, Q-15). |
| **Étudiant** | Entité métier inscrite dans des classes et concernée par des présences. | Aucun parcours de connexion n’est proposé à ce stade. Ses données apparaissent dans les vues autorisées des trois rôles. | Aucun accès autonome confirmé. | Le modèle sépare Etudiant et Utilisateur. Un éventuel compte étudiant ferait l’objet d’une décision explicite (Q-10). |

## Parcours et scénarios alternatifs

### Administrateur

1. S’authentifier dans UI-01 et accéder aux entrées disponibles pour le rôle. La gestion des comptes dans UI-03 dépend de Q-11.
2. Créer ou rectifier une classe dans UI-04. Créer ou mettre à jour un étudiant dans UI-06, sous réserve de confirmer le rôle qui en est chargé.
3. Depuis UI-05, sélectionner un étudiant connu et l’associer à une classe connue. Vérifier la confirmation serveur et la présence de l’inscription dans le contexte de classe.
4. En cas de numéro d’inscription déjà utilisé ou de référence retirée depuis le chargement, afficher une erreur exploitable, préserver les entrées réutilisables et permettre une correction. En cas de transfert, d’archivage ou de désactivation, présenter uniquement les opérations approuvées et leurs effets confirmés. Une interdiction directe renvoie vers une vue autorisée sans révéler la donnée inaccessible.

### Enseignant

1. Se connecter et choisir dans UI-04 une classe accessible. Ouvrir UI-05, puis la section Séances UI-08. Créer une séance à partir du contexte classe, avec date, horaires, matière et enseignant autorisé.
2. Ouvrir la séance via UI-09 si le serveur l’autorise. Dans UI-10, récupérer la liste des étudiants concernés et les statuts déjà enregistrés. Saisir « présent », « absent » ou « en retard », puis vérifier la confirmation.
3. Si la classe est vide ou si la feuille n’a encore aucune saisie, expliquer la situation sans attribuer de statut. Sur un enregistrement incertain, relire l’état serveur avant de renvoyer une écriture. Si la séance a changé d’état ou qu’une autre saisie est concurrente, signaler le conflit et proposer de recharger la feuille en préservant les données que l’utilisateur peut réutiliser.
4. Pour clore, tenir compte des droits et de la décision sur les lignes manquantes. Une séance clôturée présente la feuille en lecture seule pour le parcours ordinaire. Annulation et correction exceptionnelle suivent des décisions distinctes encore ouvertes.

### Responsable pédagogique

1. S’authentifier et ouvrir UI-02. Consulter les nombres de séances comptabilisées, présences, absences et taux dans le périmètre autorisé.
2. Ouvrir le détail des statistiques dans UI-11 et consulter les indicateurs d’une classe. Si le seuil et le périmètre nominatif sont approuvés, repérer les étudiants à risque. Ouvrir UI-07 uniquement si le droit de consulter les données individuelles est confirmé.
3. Distinguer absence de séance comptabilisée, absence de résultats dans le périmètre et échec de chargement. Quand le dénominateur est nul, afficher une indication explicite plutôt qu’un pourcentage trompeur. Une erreur ou une perte d’autorisation doit permettre de revenir à un contexte accessible.

## Modèle métier et implications frontend

| Élément source | Implication pour l’analyse |
| --- | --- |
| **Utilisateur** utilise **Role**. Un Utilisateur enseignant prend en charge zéro à plusieurs **Seance**. Chaque séance a un enseignant. | Le compte authentifié et les droits proviennent du serveur. Le hash du mot de passe reste côté serveur. L’UML ne précise aucune association directe enseignant–classe ni méthode d’affectation à une classe. |
| Une **Classe** et un **Etudiant** ont chacun zéro à plusieurs **Inscription**. Chaque inscription lie une classe et un étudiant. | UI-05 traite l’inscription comme un lien à part entière. La date et l’état actif figurent au modèle. Le responsable de leur saisie, les inscriptions simultanées et les transferts restent ouverts. |
| Une **Classe** organise zéro à plusieurs **Seance**. Chaque séance a une classe et un **EtatSeance**. | UI-08 et UI-09 portent le contexte et les actions disponibles. Les valeurs proposées sont PLANIFIEE, OUVERTE et CLOTUREE. La politique d’annulation n’est pas fixée. |
| Une **Seance** contient zéro à plusieurs **Presence**. Un **Etudiant** a zéro à plusieurs enregistrements. **Presence** utilise **StatutPresence**. | UI-10 distingue une feuille vide, une ligne sans statut enregistré et une ligne portant l’un des trois statuts. Une seule présence par couple séance–étudiant. La date d’enregistrement est traçable. L’existence d’un motif dans l’UML n’établit pas le droit de saisir ou de lire une justification. |
| **StatistiqueService** analyse les présences et produit **RapportStatistique**. | UI-02 et UI-11 consomment des indicateurs cohérents, accompagnés du périmètre et de l’information permettant d’expliquer un taux. Le modèle sépare le service et le résultat du calcul des entités métier. |

Le diagramme graphique du PDF p. 4 est rogné sur les bords. Les classes, opérations et multiplicités ont été rapprochées du détail textuel du PDF p. 5 et du Mermaid complet de MD §7.4.

## Règles métier de référence

| Règle | Portée pour le frontend et dépendance |
| --- | --- |
| RM-01 | Numéro d’inscription unique. UI-06 restitue le conflit signalé par BE-04. |
| RM-02 | L’inscription relie un étudiant et une classe, avec un état actif ou inactif. UI-05 s’appuie sur BE-05 et Q-05/Q-13. |
| RM-03 | Une séance concerne une seule classe et un enseignant. UI-08 utilise les références autorisées de BE-06. |
| RM-04 | Unicité de la présence pour le couple séance–étudiant. UI-10 réduit les soumissions répétées et BE-07 protège l’intégrité. |
| RM-05 | Statuts PRESENT, ABSENT ou RETARD. UI-10 distingue une valeur de l’absence de saisie, et Q-01 fixe l’effet du retard sur les calculs. |
| RM-06 | États PLANIFIEE, OUVERTE, CLOTUREE. UI-08, UI-09 et UI-10 affichent le cycle et les actions autorisées par BE-06. |
| RM-07 | Une clôture bloque la modification ordinaire. Une correction exceptionnelle doit être autorisée et tracée si ce parcours est retenu (Q-06). |
| RM-08 | Les taux portent sur les séances pertinentes et comptabilisées. La convention et ses cas limites relèvent de Q-01 à Q-05 et Q-07/Q-09. |

MD §6 et PDF p. 3 proposent deux calculs individuels. Le taux de présence est le nombre de présences comptabilisées divisé par le nombre de séances comptabilisées, multiplié par 100. Le taux d’absence utilise le nombre d’absences comptabilisées au numérateur. La référence proposée pour le dénominateur est l’ensemble des séances clôturées et comptabilisées auxquelles l’étudiant était inscrit. Les numérateurs, le périmètre du dénominateur et l’agrégation par classe restent à valider. Avec la catégorie RETARD, la complémentarité des deux taux dépend de la convention retenue.

## Exigences non fonctionnelles et critères frontend

Les six thèmes de MD §5 et PDF p. 2–3 sont repris. Les comportements d’interface ci-dessous sont des propositions de vérification.

| Thème source | Critère proposé |
| --- | --- |
| Sécurité | La navigation suit les droits confirmés, y compris pour les liens directs. Une session expirée conduit à une reprise authentifiée. Un refus conserve la confidentialité des données. Le serveur contrôle les droits et conserve les hashes. |
| Intégrité | Les formulaires signalent les erreurs locales évidentes et associent les rejets serveur au champ ou à l’action. Sur une soumission, empêcher une activation répétée, afficher l’état d’enregistrement et obtenir une confirmation serveur. |
| Traçabilité | Distinguer valeurs locales et valeurs confirmées. Afficher la date d’enregistrement là où elle est autorisée et qualifier la lecture seule des séances clôturées. Les corrections exceptionnelles laissent une trace selon Q-06. |
| Ergonomie | Les principaux parcours restent utilisables au clavier et à taille d’écran réduite. Prévoir libellés, ordre de focus, retours annoncés, contraste et signalement des statuts au-delà de leur couleur. Garder le contexte classe/séance lors d’une erreur et proposer une reprise. |
| Maintenabilité | Réutiliser les états, formulaires et vues de lecture pertinents. Séparer la présentation, l’accès aux données et les règles de calcul. Les critères du cours (cohésion, couplage, suffisance, complétude, primitivité) éclairent les regroupements proposés. |
| Fiabilité | Afficher des taux cohérents entre détail et synthèse pour un périmètre comparable. Tester les absences de données, le dénominateur nul, les transitions, les inscriptions tardives et les refus d’autorisation. |

La protection des modifications non enregistrées, le retour après perte réseau et l’accessibilité du tableau de saisie sont des critères frontend proposés. Prévenir avant de quitter une saisie modifiée, préserver l’édition uniquement dans un contexte autorisé et éviter toute conservation de données sensibles après perte confirmée des droits. Les sauvegardes, la validation des références, l’unicité et les règles de calcul relèvent du backend.

## Lecture des livrables associés

- Les 12 interfaces candidates et leurs regroupements figurent dans l’[inventaire des interfaces](INTERFACE_INVENTORY.md).
- Les opérations, données et responsabilités serveur se trouvent dans les [dépendances backend](BACKEND_DEPENDENCIES.md).
- Les liens entre EF, acteurs, interfaces et critères figurent dans la [matrice de traçabilité](REQUIREMENTS_TRACEABILITY_MATRIX.md).
- Les choix portant sur les droits, les séances et le calcul restent ouverts dans le [registre des décisions métier](OPEN_BUSINESS_DECISIONS.md).

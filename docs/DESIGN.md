# Conception détaillée du back-end

Ce document décrit **comment** le back-end applique les règles du cahier des charges : modèle métier, calcul des
scores, cycle de vie d'une séance, correction des réponses libres, réapplication des quiz, et conventions de code.
L'organisation des paquets est dans [ARCHITECTURE.md](ARCHITECTURE.md), le schéma dans [DATABASE.md](DATABASE.md).

Les règles marquées **(à valider)** sont des propositions de l'équipe qui attendent une réponse du client
(A. Bossard) ou de M. Groff.

---

## 1. Modèle métier par feature

| Feature | Agrégats et objets principaux | Invariants portés par le domaine |
|---|---|---|
| `compte` | `Enseignant` (origine `LDAP`/`LOCAL`, rôle), `IdentiteEtudiant` (quiz noté) | Un compte étudiant n'ouvre jamais l'espace enseignant ; aucun mot de passe LDAP conservé. |
| `cours` | `Cours` → `VersionCours` → `PageInseree` | Un cours n'est visible que par son enseignant ; numéros de version consécutifs ; une page insérée porte une question **ou** un classement. |
| `quiz` | `Quiz` → `Question` (+ `Proposition`, `Paire`, `Motif`, `Image`, `EcranIntermediaire`), `Bareme` | Une question complète est exigée pour lancer le quiz ; une question utilisée en séance est verrouillée. |
| `seance` | `Session` → `Participant` → `Reponse` | Une réponse par participant et par question ; aucune réponse hors délai ; mode noté figé au lancement. |
| `classement` | `Classement` (quiz reliés), `LigneClassement` (calculée) | Seuls les quiz de l'enseignant sont reliés ; au moins un quiz. |
| `resultat` | `ResultatSeance`, `Correction`, `ExportCsv` | Correction après la séance seulement ; la décision manuelle prime sur les motifs. |
| `administration` | Purge, fichiers orphelins, demandes RGPD | Durées de conservation (§7). |

Les objets du domaine sont des classes Java simples (records pour les objets valeur). Les entités JPA vivent dans
`infrastructure/persistance` et sont converties vers ou depuis le domaine par l'adaptateur du dépôt.

### S'authentifier (UC1)

- Ordre : identifiant normalisé (espaces, majuscules), limite de tentatives, vérification par le port
  `AnnuaireComptes`, ouverture de la session, action sensible `connexion`.
- Limite : 5 échecs de suite bloquent l'identifiant 15 minutes après le dernier ; une réussite remet le compteur à zéro
  *(à valider)*. La tentative est comptée **avant** la vérification, pour que des essais simultanés ne dépassent pas la
  limite. Un identifiant inconnu est bloqué comme les autres.
- Un compte inconnu et un mot de passe faux donnent la même réponse, dans un temps comparable : rien ne révèle quels
  comptes existent. Les refus sont tracés dans les logs (`connexion_refusee`, `connexion_bloquee`) sans l'identifiant.
- Un administrateur se connecte et lit son profil, mais n'ouvre pas l'espace enseignant.
- Comptes provisoires (`COMPTES_PROVISOIRES`) en attendant l'annuaire : il manque l'attribut ou le groupe LDAP qui
  distingue un enseignant d'un étudiant *(à valider avec M. Groff)*.

### Importer un cours (UC2)

- Ordre : titre, écriture dans un fichier temporaire (taille réelle et SHA-256), analyse du PDF, doublon, rangement,
  enregistrement, action sensible `cours_importe`. Le fichier temporaire est supprimé dans tous les cas.
- Tout ou rien : une transaction annulée supprime le fichier rangé. Si l'issue de la validation est inconnue, le
  fichier est gardé et sera traité comme orphelin.
- Doublon : même empreinte dans un cours **non archivé** du même enseignant. Les imports d'un enseignant passent l'un
  après l'autre (ligne verrouillée), pour qu'un double clic ne crée pas deux cours. Le refus n'est tracé que dans les
  logs (`import_refuse_doublon`).
- PDF refusé : signature `%PDF-` absente du début (415) ; corrompu, sans page ou **chiffré**, même sans mot de passe
  d'ouverture (422) *(à valider)*.
- Le nom d'origine du fichier est gardé pour l'affichage, sans dossier. Ni lui, ni le titre, ni le contenu du
  fichier n'apparaissent dans les logs d'un import réussi, et les logs de PDFBox sont coupés. Seul le message du
  doublon, qui cite le titre du cours existant, est journalisé.
- Classes : `CoursImporte` et `VersionImportee` (dossier : `Cours` et `VersionCours`).

### Lister et ouvrir ses cours (E2, E3)

- Un enseignant ne lit que ses propres cours. Un cours inconnu ou d'un autre enseignant répond le même 404 : son
  existence n'est pas révélée.
- Un cours archivé n'est plus listé. Son propriétaire peut encore l'ouvrir : la réponse porte `archive` à vrai et
  l'éditeur le montre en lecture seule.
- La liste présente le cours modifié le plus récemment en premier, à date égale le dernier créé *(à valider)*.
- La dernière version est celle de numéro le plus élevé. Le nombre de quiz est celui des quiz non
  archivés qui ont au moins une page dans cette version (QUIZZARD-72).
- Lecture directe en SQL dans le modèle `CoursConsulte` (une requête, quel que soit le nombre de cours) : ces écrans
  n'appliquent aucune règle de modification.

## 2. Types de questions

| Type | Priorité | Saisie enseignant | Réponse étudiant | Validité minimale |
|---|---|---|---|---|
| `QCM` | MUST | Propositions + cases « bonne réponse » | Propositions cochées | 2 propositions, au moins 1 correcte |
| `POINTS_A_RELIER` | SHOULD | Paires (gauche, droite) | Liens gauche → droite | 2 paires |
| `REPONSE_LIBRE` | SHOULD | Motifs acceptés (simple ou regex) | Texte (1000 caractères au plus) | 1 motif |
| Vrai/faux, remise dans l'ordre, sondage, nuage de mots… | COULD | À définir | À définir | À valider avec le client |

Les réponses attendues (`est_correcte`, paires, motifs) **ne quittent jamais le serveur avant la clôture** de la
question : les DTO envoyés aux étudiants et à l'écran projeté pendant la question ne contiennent que l'énoncé, les
libellés et, pour les points à relier, les deux colonnes mélangées.

## 3. Calcul des scores (UC9, UC13)

### 3.1 Barème d'une question

- `points_max` : 1000 par défaut, entier de 0 à 2 000 *(bornes proposées par le dossier de conception, à valider
  avec le client ; 0 sert à une question d'échauffement)*.
- `decroissance_temps` : si vrai, les points baissent avec le temps de réponse, façon Kahoot.
- `points_partiels` : si vrai, une réponse partiellement juste rapporte une part des points. Refusé pour une
  `REPONSE_LIBRE`, toujours notée en tout ou rien.
- `duree_sec` : 10 à 600 secondes *(à valider)*, ou NULL pour la durée par défaut du quiz
  (`quiz.duree_par_defaut_sec`, mêmes bornes, 20 s à la création, réglée par l'UC5 :
  `PUT /api/quiz/{idQuiz}/duree`, objet de valeur `DureeQuiz`, agrégat `QuizAMinuter`).

Le barème est paramétré par l'enseignant (UC13, `PUT /api/questions/{idQuestion}/bareme`) : objet de valeur `Bareme`
de `features/quiz/domain`, dont la fabrique `Bareme.creer` contrôle les bornes ; la séance l'importe depuis ce
domaine. Il reste modifiable tant qu'aucune séance du quiz n'est lancée et non terminée (état `PREPAREE` ou
`EN_COURS`), y compris après une première séance : seuls l'énoncé et les réponses attendues sont verrouillés.
L'enregistrement verrouille la ligne du quiz (`SELECT … FOR UPDATE`) ; le lancement d'une séance (UC7) prend le
même verrou en premier, si bien qu'un paramétrage concurrent attend la fin du lancement puis est refusé (`409`). Ce
n'est pas une action sensible : événement `bareme_parametre` dans les logs seulement.

Copie figée (migration V4) : au lancement (UC7), dans la même transaction, le barème et la durée effective de chaque
question jouée sont copiés dans `seance_question` (`QuizDeSeanceRepository.figerBaremes`). Le calcul des points
(UC9, `QuestionRepository.trouverPourSeance`) et la correction des réponses libres (UC16) lisent cette copie, jamais
les colonnes de `question` : modifier le barème n'a aucun effet sur une séance lancée ou passée, et une séance notée
reste prouvable. Les séances lancées avant la V4 ont reçu le barème de leurs questions au moment de la migration.

### 3.2 Formule

```text
facteurTemps = decroissance_temps ? 1 − (t / T) / 2 : 1
points       = arrondi( points_max × tauxReussite × facteurTemps )
```

- `t` = temps de réponse en millisecondes, mesuré **par le serveur** entre l'ouverture de la question et la
  réception de la réponse ; `T` = durée de la question (`question.duree_sec`, sinon `quiz.duree_par_defaut_sec`),
  figée au lancement dans `seance_question.duree_sec`.
- `t` est borné à `[0, T]` : une réponse instantanée vaut 100 % des points, une réponse à la dernière milliseconde
  en vaut 50 %.
- `arrondi` = arrondi à l'entier le plus proche (`Math.round`).

### 3.3 Taux de réussite

| Type | Sans points partiels | Avec points partiels |
|---|---|---|
| `QCM` | 1 si les propositions cochées sont exactement les correctes, sinon 0 | `max(0, (bonnes cochées − mauvaises cochées) / nombre de bonnes)` |
| `POINTS_A_RELIER` | 1 si toutes les paires sont justes, sinon 0 | `paires justes / nombre de paires` |
| `REPONSE_LIBRE` | Tout ou rien : 1 si un motif accepte la réponse ou si l'enseignant l'a validée | Idem (pas de points partiels) |

Pas de réponse avant l'échéance : aucune ligne `reponse`, 0 point. Pénalités et bonus de série sont COULD (§9).

### 3.4 Exemples (tests unitaires attendus)

| Cas | Barème | Résultat |
|---|---|---|
| QCM juste en 0 s sur 20 s | 1000, décroissance | 1000 |
| QCM juste en 10 s sur 20 s | 1000, décroissance | 750 |
| QCM juste en 20 s sur 20 s | 1000, décroissance | 500 |
| QCM juste en 15 s, sans décroissance | 1000 | 1000 |
| QCM à 3 bonnes réponses : 2 bonnes et 1 mauvaise cochées, en 0 s | 1000, partiels | 333 |
| Relier 3 paires justes sur 4, en 0 s | 1000, partiels | 750 |
| Relier 3 sur 4, sans partiels | 1000 | 0 |

### 3.5 Points calculés et points finaux

- `points_calcules` : calculés à la réception, jamais modifiés ensuite.
- `points_finaux` : égaux aux points calculés, puis recalculés après une correction manuelle (réponse libre).
- `participant.score_total` = somme des `points_finaux` du participant ; mis à jour dans la **même transaction** que
  l'enregistrement de la réponse.

## 4. Cycle de vie d'une séance (UC7, UC8, UC9, UC14)

```mermaid
stateDiagram-v2
    [*] --> PREPAREE : enseignant lance le quiz\n(code d'accès, QR code)
    PREPAREE --> EN_COURS : première question ouverte
    state EN_COURS {
        [*] --> QuestionOuverte
        QuestionOuverte --> QuestionClose : échéance atteinte\nou clôture manuelle
        QuestionClose --> EcransIntermediaires : écrans configurés
        EcransIntermediaires --> QuestionOuverte : question suivante\n(manuel ou automatique)
        QuestionClose --> QuestionOuverte : question suivante
    }
    EN_COURS --> CLOTUREE : dernière question passée\nou clôture du quiz
    PREPAREE --> CLOTUREE : abandon
    CLOTUREE --> [*]
```

Règles :

1. Seul l'enseignant propriétaire lance, fait avancer et clôt une séance.
2. Un quiz ne peut être lancé que si toutes ses questions sont complètes ; ses questions sont alors verrouillées
   (`question.verrouillee`) : les modifier n'altère pas les séances passées.
3. Le mode noté (`session_quiz.est_notee`) est copié du quiz au lancement et ne change plus.
4. À l'ouverture d'une question : `position_courante` avance, `echeance_question = maintenant + durée`, durée
   lue dans la copie figée `seance_question.duree_sec` (UC5 : le décompte fait foi côté serveur). Une tâche
   planifiée clôt la question à l'échéance.
5. Une réponse est **refusée** (409) si la séance n'est pas `EN_COURS`, si la question n'est pas la question ouverte,
   si l'échéance est dépassée ou si le participant a déjà répondu. La contrainte unique en base est le dernier
   rempart contre les doubles envois simultanés.
6. Passage automatique (option, UC14) : la question suivante s'ouvre `delai_passage_auto_sec` après la clôture. La
   configuration exige que ce délai dépasse d'au moins 3 s le dernier écran intermédiaire de chaque question ; un
   réglage plus ancien qui ne le ferait pas est allongé d'autant. L'échéance part dans `/etat`
   (`prochainPassage`) pour le décompte de E5. Un « Suivant » de l'enseignant avant l'échéance rend la tâche sans
   effet (la séance n'est plus à la position attendue).
7. À la clôture de la séance, le code d'accès et les jetons de participants sont invalidés.

### Lancer et dérouler une séance (UC7)

- Lancement tout ou rien, dans une transaction : propriété du quiz, quiz prêt, aucune autre séance ouverte (la ligne
  de l'enseignant est verrouillée), annuaire pour un quiz noté, séance, QR code, canal temps réel, puis action
  sensible `quiz_lance`. Un refus n'est tracé que dans les logs.
- La séance présente la dernière version du cours. Ses questions sont les pages de quiz de cette version, triées par
  page du PDF puis par ordre ; `position_courante` est le rang de la page. L'UC9 retrouve la question ouverte de la
  même façon : les deux lectures doivent rester d'accord.
- « Prêt » : au moins une question, et pour chacune un énoncé, une durée et ses réponses attendues (§2). La question
  est revérifiée à son ouverture.
- Code d'accès : 16 octets tirés par `SecureRandom`, en Base64url (22 caractères). Il n'apparaît pas dans les logs
  métier ni dans `journal_evenement`.
- Une question est **ouverte** quand la séance est `EN_COURS` et qu'`echeance_question` est fixée ; la clore efface
  l'échéance. La clôture automatique part à l'échéance plus 250 ms, et les échéances en cours sont reprogrammées au
  redémarrage du serveur. Les écrans et le passage automatique en attente sont perdus à un redémarrage.
- Quiz noté sans annuaire : l'autorisation de l'enseignant est gardée dans
  `session_quiz.identite_non_verifiee_autorisee`.
- Résultat envoyé à chaque étudiant à la clôture : points, score, rang (score ; rang partagé entre ex aequo,
  §7) et évolution. Le classement projeté relève de la feature `classement`.
- Choix **à valider** : délai du passage automatique non réglé = 5 s ; terminer la séance pendant une question la
  clôt et publie sa correction.

### Configurer le déroulé du quiz (UC14)

- Le déroulé est porté par le quiz (`est_note`, `passage_automatique`, `delai_passage_auto_sec`, `affichage_cours`)
  et par ses questions (`ecran_intermediaire`), sans migration. Feature `quiz` : `QuizAConfigurer`, `Deroule`,
  `PassageQuestion`, `AffichageCours`, `SequenceEcrans`, `EcranIntermediaire` ; l'exécution en séance reste dans
  `seance` (`FinDeQuestion`, `MinuterieSeance`), qui lit les écrans par son propre SQL.
- Tout ou rien : tout est contrôlé avant la première écriture ; ligne du quiz verrouillée comme pour le barème et le
  lancement. Seuls les écrans qui ont changé sont réécrits (`DELETE` puis `INSERT` pour la question).
- Refus pendant une séance `PREPAREE` ou `EN_COURS` (`409 QUIZ_EN_SEANCE`), comme l'UC13 : le dossier ne cite que
  `EN_COURS`, mais les écrans et le passage d'une séance préparée sont lus en direct à chaque clôture.
- Le mode noté est copié dans la séance au lancement ; son changement est l'action sensible `mode_quiz_modifie`.
- Écrans d'une question créée (UC3) : `BONNE_REPONSE` à 0 s, `REPARTITION` à 3 s (pourcentages affichés).
- Choix **à valider** : bornes du dossier (délai 3 à 60 s, écrans à 30 s au plus, 3 à 10 lignes de classement) ;
  délais des écrans **strictement** croissants avec le rang (deux écrans au même instant ne seraient pas visibles
  tous les deux) ; `affichageCours` (« Points à clarifier », point 8).

### Rejoindre une séance

| Mode | Étapes | Règles |
|---|---|---|
| Non noté | Lien ou QR code → pseudonyme → entrer | Pseudonyme de 2 à 20 lettres ou chiffres (au moins une lettre), unique dans la séance (un autre est proposé en cas de doublon) ; aucun compte. |
| Noté | Lien ou QR code → identifiant + mot de passe IUT → entrer | Rôle étudiant exigé ; un pseudonyme d'affichage est proposé ; une nouvelle connexion du même compte remplace la précédente. |
| Noté, annuaire indisponible | L'enseignant autorise l'entrée « identité non vérifiée » | Nom et identifiant saisis, `identite_verifiee = false`, signalés dans les résultats et l'export. |

- Pseudonyme : nettoyé avant tout contrôle (normalisation Unicode NFC, espaces de début et de fin retirés), puis 2 à
  20 caractères, uniquement des lettres (accents compris, `\p{L}`) et des chiffres, dont au moins une lettre : ni
  espace, ni tiret, ni ponctuation, ni emoji (ticket 82, même règle dans le front). L'unicité se compare à
  l'identique, comme la contrainte `uq_participant_pseudonyme` : `Alice` et `alice` sont deux pseudonymes
  **(à valider)**. Le pseudonyme proposé ajoute 2, 3, 4… à la fin (`Alice2`) en restant à 20 caractères ; si la
  racine raccourcie ne garde plus de lettre, elle est prise à la fin du pseudonyme.
- Jeton de participant : 32 octets tirés par `SecureRandom`, encodés en Base64url (43 caractères) ; seule son
  empreinte SHA-256 (64 caractères hexadécimaux minuscules) est stockée dans `participant.jeton_reconnexion`.
- Entrée tout ou rien : le participant est enregistré dans une transaction, l'écriture est forcée, et le nombre de
  connectés n'est diffusé à l'enseignant qu'après le commit.
- Quiz noté (UC15) : l'annuaire est appelé **avant** la transaction (jusqu'à 2 s par échange), pour ne pas garder une
  connexion à la base pendant l'attente. L'écriture, courte, verrouille la séance (`SELECT … FOR UPDATE`) et relit son
  état : deux connexions simultanées du même compte passent l'une après l'autre, la seconde reprend la place de la
  première. La reprise n'écrit que le jeton et la dernière activité, jamais le score.
- Vérification dans l'annuaire : recherche de la fiche avec le compte de lecture, puis liaison avec cette fiche et le mot de
  passe. Un mot de passe vide est refusé avant l'appel (liaison anonyme) ; l'identifiant est un paramètre du filtre, donc
  échappé ; l'identifiant enregistré est celui de l'annuaire, en minuscules.
- Entrée non vérifiée : refusée si l'annuaire répond ou si l'identifiant est déjà présent dans la séance, sinon connaître
  l'identifiant d'un camarade suffirait pour prendre sa place.
- Journal : `etudiant_connecte` et `etudiant_entre_non_verifie` sont des actions sensibles dont l'acteur est l'identifiant
  de l'étudiant (colonne `acteur` seulement) ; `mode_non_verifie_modifie` trace la décision de l'enseignant. Les refus
  (`connexion_refusee_…`) vont dans les logs, avec l'identifiant de séance seulement.
- Arrivée en retard : le participant rejoint la question en cours, sans points pour les questions manquées.
- Coupure réseau : le front renvoie son jeton de reconnexion ; le participant retrouve la question en cours et ses
  réponses déjà confirmées.
- Le nombre de tentatives LDAP est limité, comme le nombre de participants créés par un même appareil dans une séance :
  3 **(à valider)**, pour qu'un étudiant puisse entrer de nouveau si le réseau coupe avant qu'il reçoive son jeton.
  L'entrée est comptée avant l'écriture, puis retirée si la transaction est annulée ; une reprise ne compte pas
  (`LimiteurEntrees`, QUIZZARD-81).

## 5. Réponses libres et motifs (UC4, UC9, UC16)

### Normalisation

Avant toute comparaison, le texte est normalisé : suppression des espaces en début et en fin, espaces multiples
réduits à un seul, passage en minuscules, accents conservés **(à valider)**. Le texte normalisé est celui qui
regroupe les réponses identiques dans `correction.texte_normalise`.

### Motifs

| Mode | Comportement |
|---|---|
| `SIMPLE` | Égalité avec le texte normalisé ; `*` remplace n'importe quelle suite de caractères **(à valider)**. |
| `REGEX` | Expression régulière appliquée au texte normalisé, sur toute la chaîne. |

Protection du serveur (cahier des charges §4.3) :

- Motif de 500 caractères au plus, réponse de 1000 caractères au plus.
- Moteur d'expressions régulières **à temps linéaire** (RE2/J) plutôt que `java.util.regex`, pour qu'un motif
  pathologique ne bloque pas le serveur ; à défaut, exécution avec délai maximal.
- Le motif est compilé et testé à l'enregistrement (`POST /api/questions/{id}/motifs/test`) : un motif invalide est
  refusé (422).

### Statuts de correction

```mermaid
stateDiagram-v2
    [*] --> ACCEPTEE_PAR_MOTIF : un motif accepte
    [*] --> A_EXAMINER : aucun motif n'accepte
    ACCEPTEE_PAR_MOTIF --> VALIDEE : décision enseignant
    ACCEPTEE_PAR_MOTIF --> REFUSEE : décision enseignant
    A_EXAMINER --> VALIDEE : décision enseignant
    A_EXAMINER --> REFUSEE : décision enseignant
```

Les questions qui ne sont pas des réponses libres ont le statut `SANS_OBJET`.

- Pendant la séance, la correspondance par motifs donne des points **provisoires**.
- Après la séance, l'enseignant valide ou refuse chaque groupe de réponses identiques ; la décision prime sur les
  motifs, elle est journalisée (`correction`, `journal_evenement`).
- Un motif supplémentaire peut être **testé** sur les groupes `A_EXAMINER` : il propose « Valider » pour ceux qu'il
  accepte, sans rien écrire ni être ajouté à la question (verrouillée depuis la séance).
- « Enregistrer et recalculer » met à jour `points_finaux` et `score_total` ; les classements, calculés à la lecture,
  suivent.
- Un quiz noté ne doit pas servir à l'évaluation tant qu'il reste des réponses `A_EXAMINER` : les résultats l'indiquent.

### Corriger les réponses libres (UC16)

- Feature `resultat` : `SeanceACorriger`, `CorrectionQuestion`, `GroupeReponses`, `ReponseACorriger` sont des vues de
  la séance limitées à ce cas, lues par les adaptateurs SQL de `resultat` (jamais l'infrastructure de `seance`).
  `Bareme` vient du domaine `quiz` ; normalisation, statuts et moteur de motifs viennent du domaine `seance`.
- Préconditions, dans l'ordre, communes aux trois routes : séance existante (404), de l'enseignant connecté (403),
  `CLOTUREE` (409 `SEANCE_NON_TERMINEE`) ; question jouée dans la séance, c'est-à-dire présente dans
  `seance_question` (404), et à réponse libre (422 `QUESTION_NON_LIBRE`).
- Groupes : réponses de la question données par les participants de la séance, regroupées par
  `TexteReponse.normaliser` ; les plus nombreux d'abord, puis par texte. Exemple affiché : le premier texte reçu.
- Points : une réponse validée reçoit `Bareme.calculerPoints(tempsReponseMs, T, 1)` avec le barème et `T` figés
  (exemple : 1 000 points, décroissance, T = 30 s, réponse en 12 s → 800) ; refusée, 0. `points_calcules` ne change
  jamais. Valider une réponse déjà acceptée par motif change son statut, pas ses points.
- Une décision peut être changée : écriture « insérer ou mettre à jour » sur `uq_correction_texte`, l'identifiant de
  la correction est conservé. Reprendre la même décision ne modifie aucune réponse.
- Tout ou rien : toutes les décisions sont contrôlées (`GroupeInconnuException`, 422) avant la première écriture ; la
  ligne de la séance est verrouillée (`SELECT … FOR UPDATE`). Ordre des écritures : corrections, réponses (lot
  `UPDATE`), scores (une requête qui ne touche que les scores changés et renvoie l'ancien et le nouveau).
- Action sensible `reponses_libres_corrigees` : `cible` (idSession), `idQuestion`, `nbGroupes`, `nbReponses`,
  `nbParticipantsModifies`. Ni texte de réponse ni pseudonyme dans les logs ; les objets qui portent un texte ou un
  pseudonyme le masquent dans `toString()`.

## 6. Réapplication des quiz sur une nouvelle version (UC6)

Les quiz sont liés au **cours**, pas à une version ; seules les `page_inseree` sont liées à une version.

1. L'enseignant importe une nouvelle version : `version_cours.numero + 1`. Refusé si le PDF est celui de la version
   actuelle, ou si une séance d'un quiz du cours est préparée ou en cours.
2. Chaque page insérée de la version précédente est reprise, sauf celles d'une question ou d'un quiz archivé. Le back
   (`ReapplicationQuiz`) cherche dans le nouveau PDF la page qui la précédait :
   - repère = les 300 derniers caractères du texte de cette page, relu dans l'ancien PDF (ou `repere_texte`, si
     l'ancien PDF n'est plus lisible) ;
   - ressemblance = part des mots distincts du repère présents dans une page du nouveau PDF, sans tenir compte des
     majuscules ni des nombres (numéro de diapositive) ; la page la plus ressemblante est retenue à partir de 80 % ;
   - à égalité, la page de même numéro l'emporte, sinon la plus proche, à vérifier ;
   - repère de moins de 5 mots distincts, texte illisible ou page non retrouvée : numéro conservé, ramené au nombre
     de pages du nouveau PDF, à vérifier.
3. Les pages sont créées avec `valide = false` et un état : `INCHANGEE`, `DEPLACEE` ou `A_VERIFIER`. Une page encore à
   vérifier lors d'un nouvel import le reste. Celles proposées au même endroit gardent leur ordre.
4. L'enseignant voit l'aperçu, déplace (ce qui valide la page) ou retire des pages, puis valide le reste d'un coup.
   Aucun quiz du cours ne se lance avant (`VERSION_A_VALIDER`).

Import et lancement verrouillent les quiz du cours : simultanés, ils passent l'un après l'autre et le second est
refusé. Les seuils (80 %, 5 mots) sont à confirmer par un prototype sur de vrais cours *(à valider)*.

## 7. Classements (UC10 à UC12)

- **Classement de séance** : participants triés par `score_total` décroissant ; les ex aequo partagent le même rang et
  le rang suivant est sauté (1, 2, 2, 4 ; deux paires d'ex aequo : 1, 1, 3, 3). Règle du client du 09/12/2026, reprise
  dans les cahiers UC11, UC12 et UC17. À l'affichage, les ex aequo se suivent dans l'ordre alphabétique de leur
  pseudonyme (accents rangés à leur lettre, majuscules et minuscules confondues). Règle du client : ni le temps de
  réponse ni l'ordre d'arrivée ne comptent.
- **Classement enregistré (UC10)** : simple (un quiz) ou cumulé (plusieurs quiz, de cours différents si besoin).
  Au moins un quiz relié, nom unique pour l'enseignant (majuscules confondues). Lignes calculées à la lecture à
  partir de **toutes les séances closes** des quiz reliés (une séance préparée ou en cours ne compte pas) : somme
  de `participant.score_total` par personne. Identification d'une même personne : `identifiant_ldap` en quiz noté ;
  pseudonyme identique (au mieux, sans tenir compte des majuscules ni des espaces autour) en quiz non noté. Une
  personne qui joue un quiz noté puis un quiz non noté compte donc deux fois. Pseudonyme affiché : celui de la
  séance la plus récente. Départage : comme le classement de séance. Supprimer un classement retire ses pages des
  cours ; l'historique des séances n'est jamais touché.
- **Évolution** : chaque ligne indique les places gagnées ou perdues depuis la question précédente, avec un symbole
  pour ne pas dépendre de la couleur.
- **Confidentialité** : l'écran projeté et la page de classement n'affichent que pseudonymes et scores ; l'étudiant
  ne reçoit que son propre rang.
- **Un seul calcul** (UC7, UC11, UC12) : le rang envoyé à l'étudiant à la clôture, le classement projeté (route et
  message `…/classement`) et la reprise du rang par l'étudiant passent tous par `ClassementDeSeance`, à la dernière
  question close. Les résultats de séance (UC17) suivent la même règle.
- **Publication** : à chaque clôture, l'UC7 publie l'événement `QuestionCloturee` (`shared`) ; la feature
  `classement` le reçoit après la validation de la transaction et diffuse le classement projeté, sauf si la séance
  est close ou sans participant (donc pas quand l'enseignant termine la séance pendant une question).

## 8. Résultats et export (UC17, UC18)

- Par question : taux de réussite, répartition des réponses, temps moyen. Les questions suivent la position figée
  au lancement (`seance_question.position`, V8), pas les pages actuelles : modifier une question jouée crée une copie
  qui la remplace dans les pages, sans réordonner les séances passées (QUIZZARD-138).
- Par participant : rang, pseudonyme (ou identité en quiz noté, visible du seul enseignant propriétaire), score,
  détail des réponses, marque « identité non vérifiée ».

### Exporter les résultats en CSV (UC18)

- Un fichier par séance terminée, pour son seul enseignant. `ExporterResultatsUseCase` réutilise les lectures et le
  calcul de l'UC17 (`ResultatSession.calculer`) ; la mise en forme est une fonction pure du domaine (`ExportCsv`), sans
  bibliothèque externe. Le fichier est construit en mémoire et le serveur n'en garde aucune copie.
- Format : UTF-8 avec BOM (ouverture correcte dans Excel), séparateur `;`, lignes terminées par CRLF. Une valeur qui
  contient `;`, un guillemet ou un retour à la ligne est mise entre guillemets, ses guillemets sont doublés.
- Colonnes : Rang, Nom, Prénom, Identifiant, Identité vérifiée (oui ou non), Pseudo, une par question, Total. Un quiz
  non noté n'a aucune colonne d'identité (elle n'est même pas lue en base). Identité inconnue : cellules vides.
- Titre d'une question : `Q1 - énoncé`, retours à la ligne remplacés par des espaces ; un énoncé de plus de
  60 caractères est réduit aux 60 premiers, suivis de « … » **(titre et limite à valider avec le client)**.
- Formules : un nom ou un identifiant non vérifié est saisi par l'étudiant. Toute valeur de texte qui commence par
  `=`, `+`, `-`, `@`, une tabulation ou un retour chariot est précédée d'une apostrophe.
- Nom du fichier : titre du quiz en minuscules, sans accent, le reste remplacé par des tirets, puis la date de clôture ;
  `-provisoire` à la fin pour un quiz noté qui a encore des réponses à examiner.
- Transaction `REPEATABLE READ` : la séance est lue en plusieurs requêtes ; une correction (UC16) enregistrée au même
  moment ne peut pas donner un total différent de la somme des points.
- Action sensible `resultats_exportes` : `cible` (idSession), `estNote`, `nbQuestions`, `nbParticipants`,
  `nbReponsesAExaminer`. Ni identité, ni pseudonyme, ni nom de fichier. Si la trace échoue, l'export échoue (500).

## 9. Fonctions COULD (plus tard)

- Pénalité pour mauvaise réponse : points négatifs bornés, total de séance jamais négatif.
- Bonus de série de bonnes réponses.
- Nouveaux types de questions (§2).
- Deux modes d'affichage du cours en séance (`quiz.affichage_cours`).

## 10. Conventions de code

### Langue et nommage

- **Code métier en français** : classes, méthodes, variables, tables (`Cours`, `importerCours`, `score_total`).
  Les termes techniques imposés restent en anglais (`Controller`, `Repository`, `Config`, `Dto` en suffixe).
- Classes : `PascalCase` ; méthodes et variables : `camelCase` ; constantes : `MAJUSCULES_AVEC_TIRETS_BAS`.
- Tests : méthodes en `snake_case` qui décrivent le comportement (`une_reponse_hors_delai_est_refusee`).
- Événements de journal : `snake_case` au passé (`cours_importe`, `session_lancee`), 30 caractères au plus pour une
  action sensible.

### Couches

- Contrôleur : traduit HTTP ↔ DTO, valide la forme (`@Valid`), appelle **un** cas d'usage. Aucune règle métier.
- Cas d'usage : une classe par intention (`ImporterCours`, `RepondreQuestion`), reçoit ses ports par constructeur,
  porte la transaction (`@Transactional`) et vérifie le propriétaire.
- Domaine : règles et invariants ; lève des exceptions métier nommées (`CoursIntrouvableException extends
  ExceptionIntrouvable`).
- Adaptateurs : implémentent les ports, convertissent entités JPA ↔ domaine.
- Injection par constructeur uniquement (pas de `@Autowired` sur un champ dans le code de production).
- Classes de configuration et adaptateurs en visibilité paquet quand c'est possible.

### Erreurs

- Ne jamais créer de nouvelle correspondance exception → statut HTTP : hériter d'une catégorie de `shared.domain`.
- Les messages d'erreur sont lus par l'utilisateur : en français, clairs, **sans donnée personnelle** (identifiants
  techniques seulement).

### Journalisation

- Utiliser le port `JournalEvenements` dans les cas d'usage, jamais un logger directement.
- Jamais de nom, de pseudonyme, d'e-mail, de mot de passe, de texte de réponse ni de contenu de fichier dans les logs.
  Ni de jeton de participant, ni d'empreinte de jeton. Les objets de l'UC8 qui portent ces valeurs
  (`Pseudonyme`, `ParticipantEntrant`, DTO) masquent leur contenu dans `toString()`.
- Hibernate recopie les valeurs d'une violation de contrainte PostgreSQL dans ses logs (`Key (id_session,
  pseudonyme)=(3, Alice) already exists`) : le logger `org.hibernate.orm.jdbc.error` est coupé dans
  `application.properties`. L'exception reste levée et traduite par `GestionnaireErreurs`, sans valeur.
- `actionSensible` pour : connexion, import, suppression, archivage, lancement de séance, correction, export.

### Tests

| Couche | Type | Outils |
|---|---|---|
| Domaine | Tests unitaires purs (calcul des scores, normalisation, états) | JUnit 5, AssertJ |
| Application | Cas d'usage avec ports simulés | JUnit 5, doublures écrites à la main ou Mockito |
| Infrastructure web | Contrôleurs, sécurité, format des erreurs | `@SpringBootTest` + MockMvc |
| Persistance | Dépôts et migrations | Testcontainers PostgreSQL 18 |
| Temps réel | Diffusion STOMP | Client STOMP de test |
| Charge | 300 participants | Script de charge (cahier de recette) |

# Cas d'utilisation : Supprimer des contenus volumineux ou orphelins (UC20)

> Auteur : Sergio Teixeira Goncalves. Dossier de conception QUIZZARD-219, story QUIZZARD-27.
> Sources : cahier des charges §3.5.2 (figure 26) et §5.2.10 (écran E12, figure 40), repris dans la fiche UC20 du
> front ; code et schéma du back au 18/12/2026 ; dossier UC19 (QUIZZARD-215). **(proposé)** : choix de ce dossier.
> **(à valider)** : attend une réponse du client.

## 1. Définition

En tant qu'administrateur de l'application,\
Je souhaite supprimer les cours, les quiz et les fichiers volumineux ou sans quiz associé,\
Afin de libérer l'espace de stockage sans jamais toucher à l'historique des quiz.

**Acteurs :** administrateur ; enseignant propriétaire, averti à sa prochaine connexion.

**Objets métier :** ContenuASupprimer, Action, ResultatSuppression, FichierOrphelin, AvisEnseignant.

**Informations nécessaires :** le contenu ou le fichier choisi dans E12, et la confirmation de l'administrateur.

**Résultat attendu :** la place est libérée, le contenu est archivé ou supprimé, et l'historique des séances est intact.

**Écran :** E12 « Administration », élément 5 « Supprimer » et sa fenêtre de confirmation ; bandeau sur E2.

**Hors périmètre :** la suppression d'une séance ou d'un participant (RGPD), la purge à échéance, la restauration
(sauvegarde quotidienne seulement).

### Règles

1. Seul l'administrateur supprime, après avoir lu l'impact et confirmé.
2. **Contenu avec des séances :** il est **archivé** et ses fichiers sont supprimés. Les questions, les réponses et
   les scores restent consultables (UC17).
3. **Contenu sans séance :** il est supprimé entièrement, lignes et fichiers.
4. **Archiver un cours archive aussi tous ses quiz (proposé).** Le lancement d'une séance (UC7) ne contrôle que
   `quiz.archive` : sans cette règle, un quiz d'un cours archivé pourrait encore être lancé, sans son PDF.
5. **Archiver un quiz retire ses pages** de la dernière version du cours **(proposé)**, comme la suppression d'une
   question. Les versions passées gardent leurs pages.
6. **Séance ouverte :** si une séance est `PREPAREE` ou `EN_COURS`, rien n'est supprimé (409) **(proposé)**.
7. **Classement :** un quiz supprimé est retiré des classements. S'il est le seul quiz d'un classement, la
   suppression est refusée (409) **(proposé)** : un classement garde au moins un quiz (UC10).
8. **Contenu déjà archivé :** la suppression reste possible et retire les fichiers restants. S'il n'y en a plus,
   l'espace libéré vaut 0.
9. **Fichier orphelin :** le serveur vérifie de nouveau qu'il est orphelin (UC19, règles 8 et 9) avant de le
   supprimer. Une image sans question perd aussi sa ligne `image`.
10. **La base d'abord, les fichiers ensuite.** Un fichier n'est supprimé qu'une fois la transaction validée. En cas
    d'échec, il devient orphelin et l'administrateur le retrouve dans E12.
11. **Espace libéré :** somme des tailles des fichiers réellement supprimés.
12. Toute suppression est journalisée : qui, quoi, quand, espace libéré.
13. L'enseignant propriétaire est averti à sa prochaine connexion (figure 26). Pas d'avis pour un fichier orphelin.

## 2. Cas d'erreur

| Cas | Exception ou origine | HTTP | Code | Message |
|-------------------|---------------------|--------|----------------------|------------------------------|
| Session absente ou expirée | Spring Security | 401 | — | « Vous devez être connecté. » |
| Compte enseignant, ou jeton CSRF absent | Spring Security | 403 | — | « Action non autorisée. » |
| Identifiant qui n'est pas un nombre | Spring | 400 | — | « La requête est mal formée. » |
| Cours inexistant ou déjà supprimé | CoursIntrouvable | 404 | `COURS_INTROUVABLE` | « Ce contenu n'existe plus. » |
| Quiz inexistant ou déjà supprimé | QuizIntrouvable | 404 | `QUIZ_INTROUVABLE` | « Ce contenu n'existe plus. » |
| Fichier inconnu, déjà supprimé ou plus orphelin | FichierIntrouvable | 404 | `FICHIER_INTROUVABLE` | « Ce fichier n'existe plus ou est de nouveau utilisé. » |
| Séance préparée ou en cours | ContenuEnSeance | 409 | `QUIZ_EN_SEANCE` | « Une séance est en cours : réessayez après sa clôture. » |
| Seul quiz d'un classement | DernierQuizClassement | 409 | `DERNIER_QUIZ_CLASSEMENT` | « Ce quiz est le seul d'un classement : il ne peut pas être supprimé. » |
| Avis inexistant ou d'un autre enseignant | AvisIntrouvable | 404 | `AVIS_INTROUVABLE` | « Avis introuvable. » |
| Base de données en panne | Accès aux données | 500 | `ERREUR_SERVEUR` | « Une erreur est survenue. Réessayez dans un instant. » |

- Les exceptions sont créées dans `administration/domain` avec le suffixe `Exception`. Elles héritent de
  `ExceptionIntrouvable` ou de `ExceptionConflit` : `GestionnaireErreurs` ne change pas.
- Un `idFichier` illisible, ou un chemin qui sort du dossier de stockage, reçoit aussi `FICHIER_INTROUVABLE`.
- Un fichier impossible à supprimer n'est pas une erreur pour l'administrateur : la réponse reste 200 et l'espace
  libéré ne le compte pas.

## 3. Diagrammes

Le cas est décrit par cinq diagrammes : le cas d'utilisation, les étapes fonctionnelles, deux séquences (contenu, puis
fichier orphelin) et les classes du back.

### Cas d'utilisation

![Figure 1 : cas d'utilisation de l'UC20](figures/uc20-cas-utilisation.png)

L'UC20 a trois points d'extension, un par type de contenu : avec séances, sans séance, ou fichier orphelin.

### Étapes fonctionnelles

![Figure 2 : étapes fonctionnelles de l'UC20](figures/uc20-activite.png)

Le navigateur annonce l'impact avec les valeurs de la liste. La décision finale revient au serveur.

### Séquence : cours ou quiz

![Figure 3 : séquence de la suppression d'un cours](figures/uc20-sequence.png)

La transaction se termine avant la suppression des fichiers (règle 10).

### Séquence : fichier orphelin

![Figure 4 : séquence de la suppression d'un fichier orphelin](figures/uc20-sequence-orphelin.png)

La liste des orphelins est recalculée : un fichier redevenu utile depuis l'affichage n'est pas supprimé.

### Classes

![Figure 5 : classes de l'UC20](figures/uc20-classes.png)

Gris : infrastructure. Bleu : application. Jaune : domaine. Les implémentations des interfaces ne sont pas dessinées :
DisqueFichiersStockage, PostgresRetraitRepository, PostgresAvisRepository et PostgresJournalEvenements (shared).

## 4. Spécifications techniques

### Routes

| Méthode et route | Accès | Réponse |
|------------------------------------------|----------------|--------------------------|
| `DELETE /api/admin/cours/{idCours}` | Administrateur | 200, résultat |
| `DELETE /api/admin/quiz/{idQuiz}` | Administrateur | 200, résultat |
| `DELETE /api/admin/fichiers/orphelins/{idFichier}` | Administrateur | 200, résultat |
| `GET /api/avis` | Enseignant | 200, avis non lus |
| `POST /api/avis/{idAvis}/lecture` | Enseignant | 204 |

Les trois `DELETE` reprennent le contrat déjà utilisé par le front. Les deux routes d'avis sont proposées ici. Les
`DELETE` et le `POST` exigent le jeton CSRF.

### Contrat de la route `DELETE /api/admin/cours/{idCours}`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | SuppressionController.supprimerCours, qui appelle SupprimerContenuUseCase |
| Accès | Administrateur ; rôle et jeton CSRF vérifiés par Spring Security avant le contrôleur |
| Requête | `idCours` dans le chemin, aucun corps |
| Réponse | 200, ResultatResponse : `resultat` (`ARCHIVE` ou `SUPPRIME`), `espaceLibere` en octets, `nombreSeancesConservees` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E12-5, après confirmation ; jamais renvoyée automatiquement |

### Contrat de la route `DELETE /api/admin/quiz/{idQuiz}`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | SuppressionController.supprimerQuiz, qui appelle SupprimerContenuUseCase |
| Accès | Administrateur ; rôle et jeton CSRF vérifiés par Spring Security avant le contrôleur |
| Requête | `idQuiz` dans le chemin, aucun corps |
| Réponse | 200, ResultatResponse : `resultat` (`ARCHIVE` ou `SUPPRIME`), `espaceLibere` en octets, `nombreSeancesConservees` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E12-5, après confirmation ; jamais renvoyée automatiquement |

### Contrat de la route `DELETE /api/admin/fichiers/orphelins/{idFichier}`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | SuppressionController.supprimerOrphelin, qui appelle SupprimerOrphelinUseCase |
| Accès | Administrateur ; rôle et jeton CSRF vérifiés par Spring Security avant le contrôleur |
| Requête | `idFichier` donné par `GET /api/admin/fichiers/orphelins`, aucun corps |
| Réponse | 200, ResultatResponse : `resultat` toujours `SUPPRIME`, `espaceLibere` en octets, `nombreSeancesConservees` toujours 0 |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E12-5, après confirmation ; jamais renvoyée automatiquement |

### Contrat de la route `GET /api/avis`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | AvisController.lister, qui appelle LireAvisUseCase.lister |
| Accès | Enseignant ; identifiant lu dans la session, jamais dans la requête |
| Requête | Aucun paramètre |
| Réponse | 200, liste de AvisResponse, du plus récent au plus ancien : `idAvis`, `type`, `titre`, `date` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E2, à l'ouverture |

### Contrat de la route `POST /api/avis/{idAvis}/lecture`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | AvisController.marquerLu, qui appelle LireAvisUseCase.marquerLu |
| Accès | Enseignant ; identifiant lu dans la session, jamais dans la requête ; jeton CSRF |
| Requête | `idAvis` dans le chemin, aucun corps |
| Réponse | 204 ; un avis déjà lu répond aussi 204 |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | Bandeau de E2, bouton « J'ai compris » |

### Exemples de réponses

Résultat d'une suppression, avec `ARCHIVE` ou `SUPPRIME` :

```json
{ "resultat": "ARCHIVE", "espaceLibere": 1932735283, "nombreSeancesConservees": 6 }
```

Avis non lus :

```json
[ { "idAvis": 4, "type": "COURS_ARCHIVE", "titre": "CM 2 Réseaux",
    "date": "2026-10-09T14:01:00+02:00" } ]
```

`DELETE /api/admin/versions/{idVersion}/fichier`, prévue dans `docs/API.md` §3.8, ne sert pas à E12 : à retirer ou à
garder pour plus tard **(à valider)**.

### Écritures en base

| Action | Cours | Quiz |
|--------------|----------------------------------------|----------------------------------------|
| Archiver | `archive = TRUE` sur le cours et ses quiz ; fichiers des versions et des images marqués supprimés | `archive = TRUE` ; pages retirées de la dernière version et renumérotées ; fichiers des images marqués supprimés |
| Supprimer | Ses quiz (colonne de droite), puis `page_inseree`, `version_cours`, `cours` | `page_inseree`, `classement_quiz`, `ecran_intermediaire`, `motif`, `paire`, `proposition`, `image`, `question`, `quiz`, dans cet ordre |

- « Marqué supprimé » : `chemin_stockage = NULL` et `date_suppression_fichier` renseignée. La contrainte de V1 impose
  les deux ensemble.
- `paire` et `proposition` passent avant `image`, et `image` avant `question` : c'est l'ordre des clés étrangères (V1,
  V5, V6).

### Transaction et verrous

1. Verrouiller le cours, puis ses quiz (`SELECT … FOR UPDATE`), dans le même ordre que l'archivage d'une question. Le
   lancement d'une séance verrouille aussi la ligne du quiz : les deux actions passent l'une après l'autre.
2. Relire les séances une fois les verrous obtenus, puis décider.
3. Écrire en base, enregistrer l'avis et l'action, valider.
4. Supprimer les fichiers un par un, puis journaliser l'espace libéré.

`SupprimerContenuUseCase` n'est donc pas transactionnel : il appelle `RetirerContenu`, qui l'est, puis supprime les
fichiers.

### Journal

| Action | Moment | Champs, identifiants seulement |
|----------------------------|--------------------------|--------------------------------|
| `contenu_archive` | Dans la transaction | `cible`, `type`, `nombreSeances` |
| `contenu_supprime` | Dans la transaction | `cible`, `type` |
| `fichiers_supprimes` | Après les fichiers | `cible`, `type`, `espaceLibere` |
| `orphelin_supprime` | Après le fichier | `cible`, `espaceLibere` |
| `fichier_non_supprime` | Échec, logs seulement | Nom du fichier sur le disque |

L'acteur, la date et l'adresse IP tronquée sont ajoutés par `PostgresJournalEvenements`. Aucun titre ni nom
d'enseignant : `actionSensible` écrit aussi dans les logs.

### Migration `V9__avis_enseignant.sql`

Le schéma n'a pas de table pour avertir l'enseignant. Prendre le prochain numéro libre au moment du développement.

```sql
CREATE TABLE avis_enseignant (
    id_avis       BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    type_avis     VARCHAR(20)  NOT NULL,
    titre_contenu VARCHAR(200) NOT NULL,
    date_creation TIMESTAMP    NOT NULL,
    date_lecture  TIMESTAMP,
    id_enseignant BIGINT       NOT NULL REFERENCES enseignant (id_enseignant),
    CONSTRAINT ck_avis_enseignant_type CHECK
        (type_avis IN ('COURS_ARCHIVE', 'COURS_SUPPRIME', 'QUIZ_ARCHIVE', 'QUIZ_SUPPRIME'))
);
CREATE INDEX ix_avis_enseignant ON avis_enseignant (id_enseignant);
```

Le titre est copié : un contenu supprimé n'a plus de ligne où le relire.

## 5. Services fonctionnels

| Classe | Couche | Rôle |
|--------------------------|----------------------|----------------------------------------|
| SuppressionController | infrastructure/web | Les trois `DELETE` |
| AvisController | infrastructure/web | Lire les avis et les marquer lus |
| SupprimerContenuUseCase | application | Enchaîne le retrait en base, les fichiers et le journal |
| RetirerContenu | application | Transaction : verrous, décision, écritures, avis |
| SupprimerOrphelinUseCase | application | Revérifie l'orphelin, le supprime et journalise |
| LireAvisUseCase | application | Avis de l'enseignant connecté seulement |
| ContenuASupprimer | domain | `decider()` : archiver, supprimer ou refuser (règles 2, 3, 6 et 7) |
| RetraitRepository | application/port | Lecture verrouillée et écritures en base |
| FichiersStockage | application/port | Supprime un fichier du dossier de stockage et renvoie sa taille |
| AvisRepository | application/port | Avis non lus, marquage |

Chaque fiche décrit une méthode du cas d'usage, du domaine ou d'une interface dont dépend le cas d'usage. Les signatures
sont en Java. Les exceptions sont celles du tableau « Cas d'erreur ».

### Interface de la méthode executer (SupprimerContenuUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Fait retirer le contenu en base, supprime ensuite ses fichiers un par un, puis journalise l'espace libéré. |
| Classe ou interface | SupprimerContenuUseCase : classe du cas d'usage, couche application, sans transaction propre |
| Données renvoyées | ResultatSuppression |
| Paramètres d'entrée | TypeContenu type, Long id |
| Exceptions levées | CoursIntrouvableException ou QuizIntrouvableException (404), ContenuEnSeanceException et DernierQuizClassementException (409) |
| API qui expose le service | `DELETE /api/admin/cours/{idCours}` et `DELETE /api/admin/quiz/{idQuiz}` |

```java
public ResultatSuppression executer(TypeContenu type, Long id)
```

### Interface de la méthode executer (SupprimerOrphelinUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Recalcule les orphelins, cherche le fichier demandé, supprime la ligne `image` s'il y en a une, puis le fichier, et journalise. |
| Classe ou interface | SupprimerOrphelinUseCase : classe du cas d'usage, couche application |
| Données renvoyées | ResultatSuppression : `SUPPRIME`, espace libéré, 0 séance |
| Paramètres d'entrée | String idFichier |
| Exceptions levées | FichierIntrouvableException (404) |
| API qui expose le service | `DELETE /api/admin/fichiers/orphelins/{idFichier}` |

```java
public ResultatSuppression executer(String idFichier)
```

### Interface de la méthode retirer (RetirerContenu)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Verrouille le contenu, décide, archive ou supprime les lignes, enregistre l'avis et journalise, dans une seule transaction. |
| Classe ou interface | RetirerContenu : classe de la couche application, à part pour que la transaction se termine avant la suppression des fichiers |
| Données renvoyées | Retrait : action faite, chemins des fichiers, nombre de séances conservées |
| Paramètres d'entrée | TypeContenu type, Long id |
| Exceptions levées | CoursIntrouvableException ou QuizIntrouvableException (404), ContenuEnSeanceException et DernierQuizClassementException (409) |
| API qui expose le service | Aucune : méthode interne, appelée par SupprimerContenuUseCase.executer |

```java
@Transactional
public Retrait retirer(TypeContenu type, Long id)
```

### Interface de la méthode decider (ContenuASupprimer)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Applique les règles 2, 3, 6 et 7 : refuse si une séance est ouverte, archive s'il y a des séances, sinon supprime, sauf si un classement perdait son dernier quiz. |
| Classe ou interface | ContenuASupprimer : objet du domaine, sans Spring ni base |
| Données renvoyées | Action : `ARCHIVE` ou `SUPPRIME` |
| Paramètres d'entrée | Aucun |
| Exceptions levées | ContenuEnSeanceException, DernierQuizClassementException |
| API qui expose le service | Aucune : méthode interne, appelée par RetirerContenu.retirer |

```java
public Action decider()
```

### Interface de la méthode trouverEtVerrouiller (RetraitRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Verrouille le cours puis ses quiz, et lit ensuite les séances, les classements et les chemins des fichiers. |
| Classe ou interface | RetraitRepository : interface de la couche application, implémentée par PostgresRetraitRepository |
| Données renvoyées | `Optional<ContenuASupprimer>`, vide si le contenu n'existe pas |
| Paramètres d'entrée | TypeContenu type, Long id |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par RetirerContenu.retirer |

```java
Optional<ContenuASupprimer> trouverEtVerrouiller(
    TypeContenu type, Long id)
```

### Interface de la méthode archiver (RetraitRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Fait les écritures de la ligne « Archiver » du tableau « Écritures en base ». Les séances ne sont pas touchées. |
| Classe ou interface | RetraitRepository : interface de la couche application, implémentée par PostgresRetraitRepository |
| Données renvoyées | Aucune (void) |
| Paramètres d'entrée | ContenuASupprimer contenu, LocalDateTime maintenant |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par RetirerContenu.retirer |

```java
void archiver(ContenuASupprimer contenu, LocalDateTime maintenant)
```

### Interface de la méthode supprimer (RetraitRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Supprime les lignes du contenu dans l'ordre du tableau « Écritures en base ». |
| Classe ou interface | RetraitRepository : interface de la couche application, implémentée par PostgresRetraitRepository |
| Données renvoyées | Aucune (void) |
| Paramètres d'entrée | ContenuASupprimer contenu |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par RetirerContenu.retirer |

```java
void supprimer(ContenuASupprimer contenu)
```

### Interface de la méthode supprimerImageLibre (RetraitRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Supprime la ligne d'une image si elle est toujours sans question et inutilisée, en une seule requête. |
| Classe ou interface | RetraitRepository : interface de la couche application, implémentée par PostgresRetraitRepository |
| Données renvoyées | `Optional<String>` : chemin du fichier, vide si l'image a été rattachée entre-temps |
| Paramètres d'entrée | Long idImage |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SupprimerOrphelinUseCase.executer ; vide devient FichierIntrouvableException |

```java
Optional<String> supprimerImageLibre(Long idImage)
```

### Interface de la méthode supprimer (FichiersStockage)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Supprime un fichier du dossier de stockage. Refuse un chemin qui en sort. Un échec est écrit dans les logs, sans exception. |
| Classe ou interface | FichiersStockage : interface de la couche application, implémentée par DisqueFichiersStockage |
| Données renvoyées | long : taille du fichier supprimé, 0 s'il était absent ou n'a pas pu être supprimé |
| Paramètres d'entrée | String chemin, relatif au dossier de stockage |
| Exceptions levées | IllegalArgumentException si le chemin sort du dossier : erreur de programmation |
| API qui expose le service | Aucune : méthode interne, appelée par SupprimerContenuUseCase et SupprimerOrphelinUseCase |

```java
long supprimer(String chemin)
```

### Interface de la méthode lister (LireAvisUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Renvoie les avis non lus de l'enseignant connecté. |
| Classe ou interface | LireAvisUseCase : classe du cas d'usage, couche application |
| Données renvoyées | `List<AvisEnseignant>`, du plus récent au plus ancien |
| Paramètres d'entrée | Long idEnseignant |
| Exceptions levées | Aucune |
| API qui expose le service | `GET /api/avis` |

```java
@Transactional(readOnly = true)
public List<AvisEnseignant> lister(Long idEnseignant)
```

### Interface de la méthode marquerLu (LireAvisUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Marque un avis comme lu, s'il appartient à l'enseignant connecté. |
| Classe ou interface | LireAvisUseCase : classe du cas d'usage, couche application |
| Données renvoyées | Aucune (void) |
| Paramètres d'entrée | Long idAvis, Long idEnseignant |
| Exceptions levées | AvisIntrouvableException (404) si l'avis n'existe pas ou appartient à un autre |
| API qui expose le service | `POST /api/avis/{idAvis}/lecture` |

```java
@Transactional
public void marquerLu(Long idAvis, Long idEnseignant)
```

### Interface de la méthode enregistrer (AvisRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Enregistre l'avis destiné à l'enseignant propriétaire. |
| Classe ou interface | AvisRepository : interface de la couche application, implémentée par PostgresAvisRepository |
| Données renvoyées | Aucune (void) |
| Paramètres d'entrée | AvisEnseignant avis |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par RetirerContenu.retirer |

```java
void enregistrer(AvisEnseignant avis)
```

### Interface de la méthode nonLus (AvisRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit les avis dont `date_lecture` est NULL. |
| Classe ou interface | AvisRepository : interface de la couche application, implémentée par PostgresAvisRepository |
| Données renvoyées | `List<AvisEnseignant>` |
| Paramètres d'entrée | Long idEnseignant |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par LireAvisUseCase.lister |

```java
List<AvisEnseignant> nonLus(Long idEnseignant)
```

### Interface de la méthode marquerLu (AvisRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Renseigne `date_lecture` si elle est vide. |
| Classe ou interface | AvisRepository : interface de la couche application, implémentée par PostgresAvisRepository |
| Données renvoyées | boolean : faux si aucun avis de cet enseignant n'a cet identifiant |
| Paramètres d'entrée | Long idAvis, Long idEnseignant, LocalDateTime maintenant |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par LireAvisUseCase.marquerLu |

```java
boolean marquerLu(
    Long idAvis, Long idEnseignant, LocalDateTime maintenant)
```

### Interface de la méthode actionSensible (JournalEvenements)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Écrit les actions du tableau « Journal » dans les logs et dans `journal_evenement`. |
| Classe ou interface | JournalEvenements : interface partagée (shared), existe déjà |
| Données renvoyées | Aucune (void) |
| Paramètres d'entrée | String nom, `Map<String, Object>` champs : identifiants et nombres seulement |
| Exceptions levées | IllegalArgumentException si le nom dépasse 30 caractères |
| API qui expose le service | Aucune : méthode interne, appelée par RetirerContenu, SupprimerContenuUseCase et SupprimerOrphelinUseCase |

```java
void actionSensible(String nom, Map<String, Object> champs)
```

### Tests attendus

- Domaine : `decider()` avec séances, sans séance, séance ouverte, seul quiz d'un classement.
- Contrôleur : 200, 400, 401, 403 (enseignant, puis CSRF absent), 404 et 409.
- Base (Testcontainers) :
  - résultats d'une séance identiques avant et après l'archivage ;
  - quiz d'un cours archivé impossible à lancer ;
  - cours sans séance supprimé avec toutes ses lignes, y compris les images de réponses ;
  - lancement et suppression simultanés : une seule des deux actions réussit.
- Fichiers : transaction annulée, fichiers intacts ; fichier impossible à supprimer, réponse 200 et fichier listé
  comme orphelin ; `idFichier` contenant `../` refusé.

## 6. Écran

| Élément | Contenu |
|--------------------------|------------------------------------------------------------|
| Bouton « Supprimer » (E12-5) | Un par ligne des contenus et des orphelins |
| Fenêtre, avec séances | « Ce cours a 6 séances conservées : il sera archivé et ses fichiers volumineux supprimés (environ 1,8 Go libérés). » |
| Fenêtre, sans séance | « Ce cours n'a aucune séance : il sera supprimé entièrement (environ 95 Mo libérés). » |
| Fenêtre, orphelin | « Ce fichier sera supprimé (3,4 Mo libérés). » |
| Rappel | « Cette action est irréversible, hors restauration de la sauvegarde quotidienne. » |
| Après succès | « « CM 2 Réseaux (v4) » archivé : 1,8 Go libérés. L'historique des séances est conservé (6 séances). » |
| Bandeau sur E2 | « L'administrateur a archivé votre cours « CM 2 Réseaux ». L'historique des séances est conservé. » et bouton « J'ai compris » |

La fenêtre et le message de succès existent déjà dans le front (QUIZZARD-197), avec ces textes. Il reste le bandeau
de E2. Les messages sont **(à valider)**.

## 7. Points à valider

| N° | Question | Proposition |
|------|------------------------------------------|----------------------------------------|
| 1 | Refuser la suppression pendant une séance ? | Oui, 409 |
| 2 | Archiver un cours archive-t-il ses quiz ? | Oui |
| 3 | Que faire du seul quiz d'un classement ? | Refuser ; l'enseignant supprime d'abord son classement |
| 4 | Les images d'un quiz archivé disparaissent aussi des résultats (E10). Est-ce accepté ? | Oui : les textes, les réponses et les scores restent |
| 5 | Comment avertir l'enseignant ? | Bandeau sur E2 à la connexion, avec la table `avis_enseignant` |

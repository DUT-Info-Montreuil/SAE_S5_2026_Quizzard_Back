# Cas d'utilisation : Suivre l'espace de stockage (UC19)

> Auteur : Sergio Teixeira Goncalves. Dossier de conception QUIZZARD-215, story QUIZZARD-26.
> Sources : maquette de l'écran E12 (cahier des charges, figure 40), extraits du cahier (§3.5) repris dans la fiche
> UC20 du front, code et schéma du back au 18/12/2026. La fiche UC19 du cahier (§3.5.1) est à relire : elle n'est pas
> dans les dépôts. **(proposé)** : choix de ce dossier. **(à valider)** : attend une réponse du client.

## 1. Définition

En tant qu'administrateur de l'application,\
Je souhaite voir l'espace occupé, les contenus les plus volumineux et les fichiers orphelins,\
Afin de libérer de la place avant que le serveur soit plein.

**Acteur :** administrateur.

**Objets métier :** OccupationStockage, SeuilAlerte, Contenu, FichierOrphelin, ActionAdministration.

**Informations nécessaires :** aucune saisie. Le serveur lit le disque, la base et le seuil configuré.

**Résultat attendu :** l'administrateur sait combien de place il reste, quels contenus en prennent le plus et quels
fichiers ne servent plus.

**Écran :** E12 « Administration », éléments 2, 3, 4 et 6.

**Hors périmètre :** la suppression (UC20, élément 5), la connexion et la déconnexion (UC1, élément 1), la purge
automatique des séances.

### Règles

1. Seul le rôle `ADMINISTRATEUR` accède à E12 et à `/api/admin/**`. Ce contrôle existe déjà (QUIZZARD-152).
2. L'administrateur voit des titres, des tailles, des dates et le nom de l'enseignant. Il ne voit jamais une réponse,
   un score, un pseudonyme ni l'identité d'un étudiant.
3. **Occupation :** espace utilisé et espace total du disque qui porte `STOCKAGE_DOSSIER`. La maquette affiche aussi
   la part de l'historique des séances et celle des fichiers orphelins.
4. **Alerte :** affichée quand l'espace utilisé atteint le seuil. La maquette montre 80 %, valeur par défaut
   réglable.
5. **Taille d'un quiz :** ses images encore présentes (questions, propositions, éléments à relier).
6. **Taille d'un cours :** les PDF encore présents de toutes ses versions, plus les images de ses quiz **(proposé)**.
   C'est l'espace que sa suppression libère. Un quiz est donc compté dans sa ligne et dans celle de son cours :
   l'écran n'additionne pas les lignes.
7. **Séances conservées :** nombre de séances clôturées du contenu, et date de la dernière.
8. **Fichier orphelin :** l'un des trois cas ci-dessous.
   - fichier du disque qu'aucune ligne `version_cours` ou `image` ne désigne ;
   - fichier resté dans `temporaire/` après un import interrompu ;
   - image sans question, qu'aucune proposition ni paire n'utilise.
9. **Délai de 24 h (proposé) :** un fichier ou une image de moins de 24 h n'est jamais orphelin. Une image envoyée
   dans l'éditeur reste sans question jusqu'à l'enregistrement : sans ce délai, l'administrateur pourrait supprimer
   l'image d'un enseignant en train d'écrire sa question.
10. Les contenus et les orphelins sont triés du plus volumineux au plus léger. Le tableau des contenus peut être trié
    autrement dans le navigateur.
11. **Journal :** les 50 dernières actions d'administration **(proposé)**, en lecture seule. L'ouverture de E12 y
    figure aussi (« Consultation » sur la maquette).

## 2. Cas d'erreur

| Cas | Origine | HTTP | Code | Message |
|-------------------|---------------------|--------|--------------|------------------------------|
| Session absente ou expirée | Spring Security | 401 | — | « Vous devez être connecté. » Le front revient à E1. |
| Compte enseignant | Spring Security | 403 | — | « Action non autorisée. » Le front ouvre E2. |
| Dossier de stockage illisible | StockageFichierException | 500 | `ERREUR_SERVEUR` | « Une erreur est survenue. Réessayez dans un instant. » |
| Base de données en panne | Accès aux données | 500 | `ERREUR_SERVEUR` | Même message. |

Ces réponses existent déjà dans `GestionnaireErreurs` : aucune nouvelle exception. Chaque bloc de E12 a sa propre
route. Si l'une échoue, les autres s'affichent et le bloc en erreur propose « Réessayer ».

## 3. Diagrammes

Le cas est décrit par quatre diagrammes : le cas d'utilisation, les étapes fonctionnelles, la séquence des appels et
les classes du back.

### Cas d'utilisation

![Figure 1 : cas d'utilisation de l'UC19](figures/uc19-cas-utilisation.png)

L'UC19 a deux points d'extension. « Contenu à supprimer » lance l'UC20 depuis une ligne d'un tableau. « Seuil atteint »
ajoute l'alerte à la jauge.

### Étapes fonctionnelles

![Figure 2 : étapes fonctionnelles de l'UC19](figures/uc19-activite.png)

Le rôle est contrôlé avant tout calcul. La consultation est journalisée une seule fois, avec l'occupation.

### Séquence

![Figure 3 : séquence de l'UC19](figures/uc19-sequence.png)

Les trois listes sont demandées en parallèle : l'échec de l'une ne bloque pas les autres.

### Classes

![Figure 4 : classes de l'UC19](figures/uc19-classes.png)

Gris : infrastructure. Bleu : application. Jaune : domaine. Flèche pointillée à triangle : implémentation d'une
interface. Les quatre objets `Response` du contrôleur portent les champs JSON de la partie 4.

## 4. Spécifications techniques

### Routes

| Méthode et route | Réponse 200 | Origine du format |
|--------------------------------|----------------------------|--------------------------|
| `GET /api/admin/stockage` | Occupation et alerte | Proposé ici |
| `GET /api/admin/contenus` | Liste des cours et des quiz | Contrat déjà utilisé par le front |
| `GET /api/admin/fichiers/orphelins` | Liste des fichiers orphelins | Contrat déjà utilisé par le front |
| `GET /api/admin/journal` | 50 dernières actions | Proposé ici |

### Contrat de la route `GET /api/admin/stockage`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | StockageController.occupation, qui appelle SuivreStockageUseCase.occupation |
| Accès | Administrateur ; rôle vérifié par Spring Security avant le contrôleur |
| Requête | Aucun paramètre |
| Réponse | 200, OccupationResponse : `totalOctets`, `utiliseOctets`, `historiqueSeancesOctets`, `orphelinsOctets`, `seuilAlertePourcent`, `alerte` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Effet | Écrit `stockage_consulte` dans le journal |
| Appelée par | E12, à l'ouverture seulement |

### Contrat de la route `GET /api/admin/contenus`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | StockageController.contenus, qui appelle SuivreStockageUseCase.contenus |
| Accès | Administrateur ; rôle vérifié par Spring Security avant le contrôleur |
| Requête | Aucun paramètre |
| Réponse | 200, liste de ContenuResponse : `type`, `id`, `titre`, `numeroVersion` (nul pour un quiz), `enseignant`, `taille`, `nombreSeances`, `dateDerniereSeance` (nulle sans séance), `archive` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E12, à l'ouverture et après chaque suppression |

### Contrat de la route `GET /api/admin/fichiers/orphelins`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | StockageController.orphelins, qui appelle SuivreStockageUseCase.orphelins |
| Accès | Administrateur ; rôle vérifié par Spring Security avant le contrôleur |
| Requête | Aucun paramètre |
| Réponse | 200, liste de FichierOrphelinResponse : `idFichier`, `nom`, `taille`, `date` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E12, à l'ouverture et après chaque suppression |

### Contrat de la route `GET /api/admin/journal`

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Route | StockageController.journal, qui appelle SuivreStockageUseCase.journal |
| Accès | Administrateur ; rôle vérifié par Spring Security avant le contrôleur |
| Requête | Aucun paramètre |
| Réponse | 200, 50 ActionResponse au plus, de la plus récente à la plus ancienne : `date`, `action` (`CONSULTATION`, `ARCHIVAGE`, `SUPPRESSION`, `SUPPRESSION_FICHIERS`), `nom`, `espaceLibere`, `nombreSeances` |
| Erreurs | Corps au format commun (`error`, `request_id`) : tableau « Cas d'erreur » |
| Appelée par | E12, à l'ouverture et après chaque suppression |

### Exemples de réponses

Tailles en octets, dates en ISO 8601.

`GET /api/admin/stockage` :

```json
{ "totalOctets": 536870912000, "utiliseOctets": 323196289024,
  "historiqueSeancesOctets": 12884901888, "orphelinsOctets": 437256192,
  "seuilAlertePourcent": 80, "alerte": false }
```

`GET /api/admin/contenus` :

```json
[ { "type": "COURS", "id": 12, "titre": "CM 2 Réseaux", "numeroVersion": 4,
    "enseignant": "J. Martin", "taille": 1932735283, "nombreSeances": 6,
    "dateDerniereSeance": "2026-09-12T10:15:00+02:00", "archive": false },
  { "type": "QUIZ", "id": 31, "titre": "Quiz révision S3", "numeroVersion": null,
    "enseignant": "J. Martin", "taille": 220200960, "nombreSeances": 2,
    "dateDerniereSeance": "2026-06-19T09:00:00+02:00", "archive": true } ]
```

`GET /api/admin/fichiers/orphelins` :

```json
[ { "idFichier": "f-dGVtcG9yYWlyZS9pbXBvcnQtNDgyOTEzLnBkZg", "nom": "import-482913.pdf",
    "taille": 432013312, "date": "2026-09-14T08:30:00+02:00" } ]
```

`GET /api/admin/journal` :

```json
[ { "date": "2026-10-09T14:02:00+02:00", "action": "SUPPRESSION_FICHIERS",
    "nom": "Quiz révision S3", "espaceLibere": 220200960, "nombreSeances": null },
  { "date": "2026-10-09T14:01:00+02:00", "action": "ARCHIVAGE",
    "nom": "Quiz révision S3", "espaceLibere": null, "nombreSeances": 2 },
  { "date": "2026-09-25T17:15:00+02:00", "action": "CONSULTATION",
    "nom": null, "espaceLibere": null, "nombreSeances": null } ]
```

- `idFichier` est opaque pour le front : `f-` suivi du chemin relatif en Base64url, ou `i-` suivi de l'identifiant
  d'une image sans question.
- `nom` d'un orphelin est son nom sur le disque, tiré au hasard. Le nom d'origine donné par l'enseignant n'est pas
  affiché.

### Calculs

| Donnée | Calcul |
|------------------------|------------------------------------------------------------|
| Total et utilisé | `FileStore` du dossier de stockage : `getTotalSpace()`, puis total moins `getUsableSpace()` |
| Historique des séances | Somme de `pg_total_relation_size` pour `session_quiz`, `seance_question`, `participant`, `correction`, `reponse`, `reponse_choix`, `reponse_lien` |
| Taille d'un contenu | Somme de `taille_octets` des lignes dont `chemin_stockage` n'est pas NULL |
| Orphelins | Fichiers du disque moins les chemins connus en base, puis images sans question, puis délai de 24 h |

Si PostgreSQL est sur un autre disque que les fichiers, la part de l'historique n'est pas incluse dans l'espace
utilisé : à vérifier sur le serveur de l'IUT **(à valider)**.

### Journal

- L'ouverture de E12 écrit `stockage_consulte` avec `JournalEvenements.actionSensible`, dans
  `GET /api/admin/stockage` seulement. Le front relit cette route à l'ouverture, pas après une suppression, pour ne
  pas créer de fausse consultation.
- `actionSensible` écrit aussi dans les logs : on n'y met que des identifiants. Le titre affiché est relu dans `cours`
  ou `quiz`. Si le contenu a été supprimé, la ligne affiche « Cours n° 12 » ou « Quiz n° 31 ».

### Configuration et base

| Propriété | Variable | Défaut |
|--------------------------------|---------------------------|----------|
| `quizzard.stockage.dossier` (existe) | `STOCKAGE_DOSSIER` | `stockage` |
| `quizzard.stockage.seuil-alerte` (à créer) | `STOCKAGE_SEUIL_ALERTE` | `80` |

Le seuil est un entier de 1 à 100 ; une autre valeur empêche le démarrage. **Aucune migration :** toutes les colonnes
utiles existent.

## 5. Services fonctionnels

| Classe | Couche | Rôle |
|--------------------------|----------------------|----------------------------------------|
| StockageController | infrastructure/web | Les quatre routes, sans règle métier |
| SuivreStockageUseCase | application | Une méthode par bloc de E12, journal de la consultation |
| OccupationStockage, SeuilAlerte | domain | Calcul de l'alerte |
| RegleOrphelins | domain | Règles 8 et 9, sans accès au disque ni à la base |
| ParcoursStockage | application/port | Taille du disque et liste des fichiers |
| ContenusRepository | application/port | Contenus, chemins connus, images sans question, taille de l'historique |
| JournalAdministration | application/port | Dernières actions d'administration |

Les adaptateurs sont dans `administration/infrastructure`. Ils lisent les tables en SQL propre à la feature, comme le
fait déjà `seance`, sans importer l'infrastructure de `cours` ou de `quiz`.

Chaque fiche décrit une méthode du cas d'usage, du domaine ou d'une interface dont dépend le cas d'usage. Les signatures
sont en Java. Les exceptions sont celles du tableau « Cas d'erreur ».

### Interface de la méthode occupation (SuivreStockageUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit le disque et la base, calcule la place des orphelins et l'alerte, puis journalise la consultation. |
| Classe ou interface | SuivreStockageUseCase : classe du cas d'usage, couche application |
| Données renvoyées | OccupationStockage |
| Paramètres d'entrée | Aucun |
| Exceptions levées | StockageFichierException si le dossier est illisible (500) |
| API qui expose le service | `GET /api/admin/stockage` |

```java
@Transactional
public OccupationStockage occupation()
```

### Interface de la méthode contenus (SuivreStockageUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Renvoie les cours et les quiz, du plus volumineux au plus léger ; à taille égale, par titre. |
| Classe ou interface | SuivreStockageUseCase : classe du cas d'usage, couche application |
| Données renvoyées | `List<Contenu>`, vide s'il n'y a aucun contenu |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | `GET /api/admin/contenus` |

```java
@Transactional(readOnly = true)
public List<Contenu> contenus()
```

### Interface de la méthode orphelins (SuivreStockageUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Réunit les fichiers du disque, les chemins connus et les images sans question, puis applique RegleOrphelins. L'UC20 l'appelle aussi avant de supprimer. |
| Classe ou interface | SuivreStockageUseCase : classe du cas d'usage, couche application |
| Données renvoyées | `List<FichierOrphelin>`, du plus volumineux au plus léger |
| Paramètres d'entrée | Aucun |
| Exceptions levées | StockageFichierException si le dossier est illisible (500) |
| API qui expose le service | `GET /api/admin/fichiers/orphelins` |

```java
@Transactional(readOnly = true)
public List<FichierOrphelin> orphelins()
```

### Interface de la méthode journal (SuivreStockageUseCase)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Renvoie les 50 dernières actions d'administration. |
| Classe ou interface | SuivreStockageUseCase : classe du cas d'usage, couche application |
| Données renvoyées | `List<ActionAdministration>` |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | `GET /api/admin/journal` |

```java
@Transactional(readOnly = true)
public List<ActionAdministration> journal()
```

### Interface de la méthode alerte (OccupationStockage)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Dit si l'espace utilisé atteint le seuil : utilisé × 100 ≥ total × seuil. |
| Classe ou interface | OccupationStockage : objet du domaine, sans Spring ni base |
| Données renvoyées | boolean |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par StockageController pour remplir `alerte` |

```java
public boolean alerte()
```

### Interface de la méthode orphelins (RegleOrphelins)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Applique les règles 8 et 9 : garde ce qui n'est relié à rien et qui a au moins 24 h. |
| Classe ou interface | RegleOrphelins : objet du domaine, sans Spring ni base, méthode statique |
| Données renvoyées | `List<FichierOrphelin>` |
| Paramètres d'entrée | Fichiers du disque, chemins connus en base, images sans question, instant présent |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.orphelins |

```java
public static List<FichierOrphelin> orphelins(
    List<FichierDisque> fichiers, Set<String> connus,
    List<ImageLibre> images, Instant maintenant)
```

### Interface de la méthode volume (ParcoursStockage)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit la taille totale et l'espace utilisé du disque qui porte le dossier de stockage. |
| Classe ou interface | ParcoursStockage : interface de la couche application, implémentée par DisqueParcoursStockage |
| Données renvoyées | Volume : total et utilisé, en octets |
| Paramètres d'entrée | Aucun |
| Exceptions levées | StockageFichierException |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.occupation |

```java
Volume volume()
```

### Interface de la méthode fichiers (ParcoursStockage)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Liste les fichiers du dossier de stockage, sous-dossiers compris, sans suivre les liens symboliques. Un fichier supprimé pendant la lecture est ignoré. |
| Classe ou interface | ParcoursStockage : interface de la couche application, implémentée par DisqueParcoursStockage |
| Données renvoyées | `List<FichierDisque>` : chemin relatif, taille, date de modification |
| Paramètres d'entrée | Aucun |
| Exceptions levées | StockageFichierException |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.orphelins et occupation |

```java
List<FichierDisque> fichiers()
```

### Interface de la méthode listerContenus (ContenusRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit les cours et les quiz avec leur taille, leurs séances clôturées et leur enseignant, sans une requête par ligne. |
| Classe ou interface | ContenusRepository : interface de la couche application, implémentée par PostgresContenusRepository |
| Données renvoyées | `List<Contenu>` |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.contenus |

```java
List<Contenu> listerContenus()
```

### Interface de la méthode cheminsConnus (ContenusRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit tous les `chemin_stockage` non NULL de `version_cours` et de `image`. |
| Classe ou interface | ContenusRepository : interface de la couche application, implémentée par PostgresContenusRepository |
| Données renvoyées | `Set<String>` : chemins relatifs |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.orphelins et occupation |

```java
Set<String> cheminsConnus()
```

### Interface de la méthode imagesSansQuestion (ContenusRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit les images dont `id_question` est NULL et qu'aucune proposition ni paire n'utilise, si leur fichier existe encore. |
| Classe ou interface | ContenusRepository : interface de la couche application, implémentée par PostgresContenusRepository |
| Données renvoyées | `List<ImageLibre>` : identifiant, chemin, taille, date d'ajout |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.orphelins et occupation |

```java
List<ImageLibre> imagesSansQuestion()
```

### Interface de la méthode tailleHistorique (ContenusRepository)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Additionne la place des sept tables de l'historique des séances (partie « Calculs »). |
| Classe ou interface | ContenusRepository : interface de la couche application, implémentée par PostgresContenusRepository |
| Données renvoyées | long : octets |
| Paramètres d'entrée | Aucun |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.occupation |

```java
long tailleHistorique()
```

### Interface de la méthode dernieres (JournalAdministration)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Lit les dernières actions d'administration dans `journal_evenement` et retrouve le titre des contenus qui existent encore. |
| Classe ou interface | JournalAdministration : interface de la couche application, implémentée par PostgresJournalAdministration |
| Données renvoyées | `List<ActionAdministration>`, de la plus récente à la plus ancienne |
| Paramètres d'entrée | int nombre : 50 |
| Exceptions levées | Aucune |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.journal |

```java
List<ActionAdministration> dernieres(int nombre)
```

### Interface de la méthode actionSensible (JournalEvenements)

| Rubrique | Contenu |
|--------------------|------------------------------------------------------------|
| Rôle | Écrit `stockage_consulte` dans les logs et dans `journal_evenement`. L'acteur et l'adresse IP tronquée sont ajoutés par l'implémentation. |
| Classe ou interface | JournalEvenements : interface partagée (shared), existe déjà |
| Données renvoyées | Aucune (void) |
| Paramètres d'entrée | String nom, `Map<String, Object>` champs : vide ici |
| Exceptions levées | IllegalArgumentException si le nom dépasse 30 caractères |
| API qui expose le service | Aucune : méthode interne, appelée par SuivreStockageUseCase.occupation |

```java
void actionSensible(String nom, Map<String, Object> champs)
```

### Tests attendus

- Domaine : alerte juste sous le seuil, au seuil et au-dessus ; chacun des trois cas d'orphelin ; image de 23 h et de
  25 h ; image sans question mais utilisée par une proposition.
- Contrôleur : 200 pour l'administrateur, 401 sans session, 403 pour un enseignant.
- Base (Testcontainers) : cours à deux versions dont une sans fichier ; quiz avec images de réponses ; contenu sans
  séance ; aucune donnée d'étudiant dans les réponses.

## 6. Écran E12

| N° | Élément | Contenu | État du front |
|------|--------------------|------------------------------------------|----------------------|
| 2 | Occupation du serveur | Jauge avec repère du seuil ; espace utilisé, seuil, historique, orphelins | À faire |
| 3 | Contenus | Enseignant, titre et type, taille, séances, dernière séance, étiquette « Archivé » | Fait, tri au choix à faire |
| 4 | Fichiers orphelins | Nom, date, taille | Fait |
| 6 | Journal des actions | Date, action, contenu, espace libéré ou séances conservées | À faire |

Au-delà du seuil, la jauge change de couleur et affiche « Espace presque plein : 85 % utilisés. » **(proposé)**.
Listes vides : « Aucun cours ni quiz. », « Aucun fichier orphelin. », « Aucune action. » **(proposé)**.

## 7. Points à valider

| N° | Question | Proposition |
|------|------------------------------------------|----------------------------------------|
| 1 | Où l'administrateur règle-t-il le seuil ? | Variable d'environnement, pas d'écran |
| 2 | Quel délai avant de déclarer un fichier orphelin ? | 24 h |
| 3 | Les anciennes versions d'un cours ont-elles leur propre ligne ? | Non, elles comptent dans la taille du cours |
| 4 | PostgreSQL et les fichiers sont-ils sur le même disque ? | À demander à l'exploitant |

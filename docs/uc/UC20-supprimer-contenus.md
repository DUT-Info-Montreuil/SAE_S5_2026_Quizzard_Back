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

### Cas d'utilisation

![Figure 1 : cas d'utilisation de l'UC20](figures/uc20-cas-utilisation.png)

### Étapes fonctionnelles

![Figure 2 : étapes fonctionnelles de l'UC20](figures/uc20-activite.png)

### Séquence

![Figure 3 : séquence de la suppression d'un cours](figures/uc20-sequence.png)

### Classes

![Figure 4 : classes de l'UC20](figures/uc20-classes.png)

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

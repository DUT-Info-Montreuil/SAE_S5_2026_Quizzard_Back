# API du back-end

Contrat entre le back-end Spring Boot et le front React : routes REST et canal temps réel (WebSocket/STOMP).

> **État actuel** : le socle (`GET /actuator/health`, format d'erreur, sécurité, CORS) et l'UC8 « Rejoindre un
> quiz » (§2). Les autres routes ci-dessous sont la **cible** proposée pour les features ; elles sont marquées par
> leur cas d'utilisation (UC) et leur priorité. Toute route ajoutée, renommée ou supprimée doit être reportée ici
> dans la même pull request, et annoncée à l'équipe front. La documentation Swagger/OpenAPI générée depuis le code (§5)
> est la référence détaillée des schémas ; ce fichier garde la vue d'ensemble.

---

## 1. Généralités

| Élément | Valeur |
|---|---|
| Préfixe | `/api` pour les routes métier ; `/api/public` pour les routes étudiants sans compte ; `/ws` pour le WebSocket |
| Format | JSON (`application/json; charset=UTF-8`), sauf import de fichier (`multipart/form-data`), PDF, images, QR code et CSV |
| Nommage JSON | `camelCase` en français (`idCours`, `dureeParDefautSec`) ; seul le format d'erreur garde `error` et `request_id` |
| Dates | ISO 8601 (`2026-11-12T14:05:00`), heure du serveur |
| Identifiants | Entiers (`id*`) ; les séances sont aussi désignées par leur `codeAcces` dans les routes publiques |
| Pagination | Inutile aux volumes prévus ; si besoin plus tard : `?page=0&taille=50` |
| Nom de fichier | En-tête `Content-Disposition` de l'export CSV (§3.7), exposé au front par CORS |
| Traçabilité | Chaque réponse porte l'en-tête `X-Request-Id`, exposé au front par CORS |
| Heure du serveur | En-tête `Date` de chaque réponse, exposé au front par CORS (calage du décompte, §4) |

### Authentification

- **Enseignant** : session HTTP côté serveur, cookie de session `HttpOnly` envoyé automatiquement par le navigateur
  (`credentials: "include"` côté front). Le front lit le jeton CSRF et le renvoie dans l'en-tête `X-XSRF-TOKEN` sur
  toute requête qui modifie des données (`POST`, `PUT`, `PATCH`, `DELETE`). La session et le jeton CSRF changent à la
  connexion : le front redemande le jeton après s'être connecté. Session fermée après 2 h sans requête *(à valider)*.
- **Étudiant** : routes `/api/public/**`. Après avoir rejoint une séance, l'étudiant reçoit un **jeton de
  participant** à renvoyer dans l'en-tête `X-Jeton-Participant`. Le jeton n'est valable que pour cette séance.
  Ces routes sont ouvertes sans session et hors CSRF : le contrôle d'accès repose sur ce jeton.
- Développement : `SECURITE_OUVERTE=true` dans `.env` ouvre toutes les routes et coupe le CSRF (jamais sur le serveur).

### Codes de statut

| Statut | Quand |
|---|---|
| `200 OK` | Lecture ou action réussie avec un corps |
| `201 Created` | Ressource créée (en-tête `Location`) |
| `204 No Content` | Action réussie sans corps |
| `400 Bad Request` | Corps JSON illisible, valeur du mauvais type dans le corps ou champ refusé par la validation (`@Valid`) : code `REQUETE_INVALIDE`, « Certaines valeurs sont invalides. ». Paramètre de chemin ou de requête au mauvais type, fichier absent : sans code, « La requête est mal formée. » |
| `401 Unauthorized` | Pas connecté, session expirée, jeton de participant absent ou invalide |
| `403 Forbidden` | Connecté sans le droit : rôle non autorisé (administrateur sur une route enseignant, enseignant sur `/api/admin/**`), ressource d'un autre enseignant ; jeton CSRF absent ou périmé. Sans session, l'absence de jeton CSRF donne `401`, sauf sur `/api/auth/connexion` (`403`) |
| `404 Not Found` | Ressource introuvable |
| `409 Conflict` | Conflit avec l'état actuel : doublon, question verrouillée, réponse hors délai ou déjà donnée, séance close |
| `413 Payload Too Large` | Fichier de plus de 50 Mo, ou image de plus de 2 Mo (`IMAGE_TROP_VOLUMINEUSE`) |
| `415 Unsupported Media Type` | Fichier qui n'est pas un PDF ou une image acceptée |
| `422 Unprocessable Entity` | Données bien formées refusées par une règle métier |
| `429 Too Many Requests` | Trop de tentatives de connexion : enseignant (`TENTATIVES_DEPASSEES`) ou étudiant d'un quiz noté (`TROP_DE_TENTATIVES`) ; trop d'entrées dans une séance depuis le même appareil (`TROP_D_ENTREES`) |
| `500 Internal Server Error` | Erreur imprévue ou contrainte de base violée : message générique et code `ERREUR_SERVEUR`, détail seulement dans les logs ; rien n'est enregistré |

### Format des erreurs

Toutes les erreurs, y compris 401 et 403, ont la même forme (`ReponseErreur`) :

```json
{
  "error": "Le cours 42 est introuvable.",
  "request_id": "8f0c6e0e-6a51-4c1e-9b0b-2f7f0f2d4c11"
}
```

Une erreur de validation (`400`, code `REQUETE_INVALIDE`, comme dans les tableaux d'erreurs du dossier de conception)
ajoute `champs`, un message par champ fautif :

```json
{
  "error": "Certaines valeurs sont invalides.",
  "request_id": "…",
  "champs": { "titre": "Le titre est obligatoire." },
  "code": "REQUETE_INVALIDE"
}
```

Une erreur métier qui a un code stable l'ajoute dans `code`, en majuscules. Le front s'en sert quand le statut ne
suffit pas à choisir le message (plusieurs causes de 409, par exemple). Sans code, le champ est absent :

```json
{
  "error": "Tu as déjà répondu.",
  "request_id": "…",
  "code": "DEJA_REPONDU"
}
```

## 2. Routes existantes

| Méthode | Route | Accès | Description |
|---|---|---|---|
| `GET` | `/actuator/health` | Public | Santé de l'application (sonde du reverse proxy et de Docker) |
| `GET` | `/api/public/sessions/{codeAcces}` | Public | UC8. Ouverture du lien ou du QR code (écran E7) : `200` `{titreCours, titreQuiz, estNotee, etat}` avec `etat` = `PREPAREE` ou `EN_COURS` ; `404` code inconnu ; `409` séance close. Si `estNotee` est vrai, le front propose la connexion avec le compte IUT |
| `POST` | `/api/public/sessions/{codeAcces}/participants` | Public | UC8. Entrer dans la séance avec un pseudonyme `{pseudonyme}` (écran E7). `201` `{idParticipant, jeton, pseudonyme}` avec `Cache-Control: no-store` ; `400` corps illisible, ou pseudonyme absent, hors taille, sans lettre ou avec un caractère autre qu'une lettre ou un chiffre (`REQUETE_INVALIDE`, `champs.pseudonyme`) ; `404` code inconnu ; `409` séance close, quiz noté (« connecte-toi avec ton compte IUT ») ou pseudonyme pris (champ `suggestion`) ; `422` pseudonyme refusé après nettoyage (`champs.pseudonyme`) ; `429` trop d'entrées depuis cet appareil (`TROP_D_ENTREES`) |

#### Rejoindre un quiz (UC8)

- **Pseudonyme** : nettoyé par le serveur (espaces de début et de fin retirés, normalisation Unicode NFC), puis
  2 à 20 lettres (accents compris) ou chiffres, avec au moins une lettre : `12345`, `Le petit` et `Jean-Paul` sont
  refusés (message « Ton pseudonyme doit faire de 2 à 20 lettres ou chiffres, sans espace ni caractère spécial. »).
  Le pseudonyme **retenu** est celui de la réponse (`Alice` pour `"  Alice  "`). L'unicité est vérifiée dans la
  séance, à l'identique : `Alice` et `alice` sont deux pseudonymes *(à valider avec le client)*.
- **Suggestion** : en cas de doublon, le serveur ajoute 2, 3, 4… à la fin (`Alice2`), en raccourcissant pour rester
  à 20 caractères. Si deux étudiants envoient le même pseudonyme au même instant, le second reçoit le même `409`
  sans `suggestion` : le front redemande un pseudonyme.
- **Jeton** : 43 caractères (Base64url). Le serveur n'en garde que l'empreinte SHA-256 : il est remis **une seule
  fois**, et la réponse qui le porte n'est jamais mise en cache (`Cache-Control: no-store`). Le front le garde pour ce
  code d'accès, l'envoie ensuite dans `X-Jeton-Participant` et dans la trame STOMP `CONNECT`, puis lit l'état par
  `GET /api/public/sessions/{codeAcces}/etat` *(UC9)* : la question en cours si le quiz a déjà commencé, sinon
  l'attente de la première question.
- **Limite par appareil** (QUIZZARD-81) : un même appareil crée 3 participants au plus dans une séance *(à valider
  avec le client ; réglage `quizzard.entrees-appareil.max`)*, puis reçoit `429` `TROP_D_ENTREES`
  « Trop d'entrées dans ce quiz depuis cet appareil. Préviens ton enseignant. ». L'appareil est reconnu par le cookie
  `quizzard_appareil` (identifiant aléatoire, `HttpOnly`, `SameSite=Lax`, 24 h), posé par le `201` des trois routes
  d'entrée : le front doit envoyer les cookies (`credentials: "include"`). Une entrée refusée et la
  reprise d'un compte (UC15) ne comptent pas.
- **Temps réel** : une fois l'entrée validée, le serveur pousse `{nombre}` sur
  `/topic/sessions/{codeAcces}/connectes` (compteur de l'écran E5). Une entrée refusée ne pousse rien. La poignée de
  main `/ws` est publique ; le jeton est contrôlé à la connexion STOMP, puis à chaque abonnement (§4).
- **Format du code d'accès** : 32 caractères au plus, lu dans l'adresse ; il est secret tant que la séance dure.
- **Messages d'erreur** : tutoyés, sans pseudonyme, jeton ni code d'accès.

Un conflit (409) qui sait proposer une valeur de remplacement ajoute `suggestion` (aujourd'hui : un pseudonyme libre
quand celui qui est demandé est déjà pris). Le champ est absent quand il n'y a rien à proposer :

```json
{
  "error": "Ce pseudonyme est déjà pris. Essaie celui qui t'est proposé.",
  "request_id": "…",
  "suggestion": "Alice2"
}
```

## 3. Routes REST prévues

Légende des priorités : **M** = MUST, **S** = SHOULD, **C** = COULD. « Ens. » = enseignant connecté (propriétaire de
la ressource), « Étu. » = étudiant avec jeton de participant, « Admin » = rôle `ADMINISTRATEUR`.

### 3.1 Compte (`compte`) : UC1, UC15

**Fait (UC1)**, écran E1 :

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | M | Jeton CSRF `{token}`, lié à la session ; `204` sans corps si le CSRF est coupé (`SECURITE_OUVERTE`) |
| `POST` | `/api/auth/connexion` | Public, jeton CSRF | M | `{identifiant, motDePasse}` → `200` profil + cookie de session |
| `GET` | `/api/auth/moi` | Ens., Admin | M | Profil connecté ; `401` si non connecté |
| `POST` | `/api/auth/deconnexion` | Ens., Admin, jeton CSRF | M | Ferme la session → `204` |

Profil renvoyé par la connexion et par `/moi` (`role` : `ENSEIGNANT` ou `ADMINISTRATEUR`) :

```json
{ "idEnseignant": 12, "nom": "Lovelace", "prenom": "Ada", "role": "ENSEIGNANT" }
```

L'identifiant est comparé sans tenir compte des majuscules ni des espaces autour. Erreurs de la connexion :

| Cas | Statut | `code` | Message |
|---|---|---|---|
| Identifiant (64 caractères au plus) ou mot de passe (128 au plus) absent ou trop long | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. (détail dans `champs`) |
| Compte inconnu ou mot de passe faux, sans distinction | `401` | `IDENTIFIANTS_INVALIDES` | Identifiant ou mot de passe incorrect. Vérifiez vos informations et réessayez. |
| Jeton CSRF absent ou périmé : redemander un jeton, puis rejouer une fois | `403` | — | Action non autorisée. |
| 5 échecs de suite sur le même identifiant : refus pendant 15 min après le dernier, même avec le bon mot de passe *(à valider)* | `429` | `TENTATIVES_DEPASSEES` | Trop de tentatives de connexion. Réessayez dans quelques minutes. |

Le dossier prévoit aussi `503` `ANNUAIRE_INDISPONIBLE` : il arrivera avec l'annuaire LDAP. D'ici là, les comptes viennent
de `COMPTES_PROVISOIRES` ([ARCHITECTURE.md](ARCHITECTURE.md) §6).

### 3.2 Cours et versions (`cours`) : UC2, UC3, UC6, UC11

**Fait (UC2) : `POST /api/cours`**, importer un PDF (écran E2). Enseignant connecté, jeton CSRF,
`multipart/form-data` :

| Champ | Contenu |
|---|---|
| `fichier` | Le PDF, obligatoire, 50 Mo au plus *(à confirmer avec le client)* |
| `titre` | 1 à 200 caractères après retrait des espaces autour, obligatoire (le front propose le nom du fichier) |
| `confirmerDoublon` | Booléen facultatif, `false` par défaut : importer un PDF déjà présent dans un autre cours |

`201`, `Location: /api/cours/{idCours}` :

```json
{ "idCours": 4, "titre": "Réseaux", "numeroVersion": 1, "nbPages": 12, "nbQuiz": 0,
  "dateModification": "2026-11-25T14:00:00" }
```

| Cas (UC2) | Statut | `code` | `error` |
|---|---|---|---|
| Fichier absent, `confirmerDoublon` illisible | `400` | — | La requête est mal formée. |
| Requête qui n'est pas en `multipart/form-data` | `415` | — | Ce type de contenu n'est pas pris en charge. |
| Fichier qui n'est pas un PDF | `415` | `FICHIER_NON_PDF` | Le fichier n'est pas un PDF. |
| Fichier de plus de 50 Mo | `413` | — | Le fichier envoyé est trop volumineux. |
| Titre absent, vide ou trop long (`champs.titre`) | `422` | `TITRE_INVALIDE` | Le titre est obligatoire (200 caractères au plus). |
| Fichier vide, 0 octet (`champs.fichier`) | `422` | `FICHIER_VIDE` | Le fichier est vide. |
| PDF corrompu, chiffré ou sans page (`champs.fichier`) | `422` | `PDF_ILLISIBLE` | Le PDF est illisible ou protégé par un mot de passe. |
| PDF déjà importé par cet enseignant dans un cours non archivé (le titre n'est pas écrit dans les logs) | `409` | `DOUBLON_COURS` | Vous avez déjà importé ce PDF dans le cours « … ». Importer quand même ? |
| Disque ou base en panne (rien n'est créé) | `500` | — | Message générique ; le front affiche « L'import a échoué, réessayez. » |

Le contrôle porte sur le contenu (signature `%PDF-` au début, lecture par PDFBox), pas sur le nom ni sur le type
annoncé. Le fichier est rangé sous un nom tiré au hasard, dans un dossier qu'aucune route ne sert. Au-delà de 100 Mo,
le serveur coupe la connexion au lieu de répondre `413` : le front contrôle la taille avant d'envoyer.

**Fait (UC2) : `GET /api/cours` et `GET /api/cours/{idCours}`**, liste « Mes cours » (écran E2) et bouton
« Ouvrir ». Enseignant connecté ; il ne voit que ses propres cours. Un cours archivé (par l'administrateur, UC20)
n'est **plus listé**, mais son propriétaire peut encore l'**ouvrir**, en lecture seule.

`GET /api/cours` → `200`, un tableau sans enveloppe (vide s'il n'a pas de cours), chaque élément ayant la forme de la
réponse de l'import, le cours modifié le plus récemment en premier *(à valider)* :

```json
[ { "idCours": 4, "titre": "Réseaux", "numeroVersion": 1, "nbPages": 12, "nbQuiz": 0,
    "dateModification": "2026-11-25T14:00:00" } ]
```

`GET /api/cours/{idCours}` → `200`, les mêmes champs plus `idVersion`, la dernière version : celle que l'éditeur (E3)
ouvre, où insérer une page (UC3) et sur laquelle lancer un quiz (UC7) ; et `archive` (booléen) : s'il vaut `true`, le
front ouvre l'éditeur en lecture seule :

```json
{ "idCours": 4, "titre": "Réseaux", "idVersion": 9, "numeroVersion": 1, "nbPages": 12, "nbQuiz": 0,
  "dateModification": "2026-11-25T14:00:00", "archive": false }
```

`numeroVersion` et `nbPages` (pages du PDF) sont ceux de la dernière version. `nbQuiz` compte les quiz non archivés
qui ont au moins une page dans cette version : supprimer la dernière page d'un quiz le retire du compte (le quiz,
lui, est conservé). `dateModification` est celle du cours.

| Cas (liste et ouverture) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| `idCours` qui n'est pas un nombre | `400` | — | La requête est mal formée. |
| Cours inexistant ou d'un autre enseignant | `404` | `COURS_INTROUVABLE` | Cours introuvable. |

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `GET` | `/api/cours` | Ens. | M | **Fait (UC2), détail ci-dessus.** Mes cours (E2) : titre, dernière version, nombre de quiz, dernière modification |
| `POST` | `/api/cours` | Ens. | M | **Fait (UC2), détail ci-dessus.** Importer un PDF → `201` cours en v1 ; `409` PDF déjà importé ; `413` ; `415` ; `422` |
| `GET` | `/api/cours/{idCours}` | Ens. | M | **Fait (UC2), détail ci-dessus.** Cours et sa dernière version |
| `PATCH` | `/api/cours/{idCours}` | Ens. | M | Renommer ou archiver `{titre?, archive?}` |
| `POST` | `/api/cours/{idCours}/versions` | Ens. | M | **Fait (UC6).** Nouvelle version du PDF (multipart, voir ci-dessous) → `201` version + pages proposées (`valide = false`) |
| `GET` | `/api/cours/{idCours}/versions/{idVersion}/fichier` | Ens. (Étu. de la séance plus tard) | M | **Fait (éditeur E3, enseignant seulement).** Le PDF (`application/pdf`), jamais servi en accès direct (voir ci-dessous) |
| `GET` | `/api/cours/{idCours}/versions/{idVersion}/pages` | Ens. | M | **Fait (UC3, éditeur E3).** Pages insérées de la version, dans l'ordre (voir ci-dessous) |
| `POST` | `/api/cours/{idCours}/pages-quiz` | Ens. | M | **Fait (UC3).** Insérer une page de quiz (voir ci-dessous) → `201` |
| `POST` | `/api/cours/{idCours}/versions/{idVersion}/pages` | Ens. | M | **Fait (UC11).** Insérer une page de classement (voir ci-dessous) → `201` |
| `PATCH` | `/api/pages/{idPage}` | Ens. | M | **Fait (éditeur E3).** Déplacer une page `{numeroPage, ordre}` → `200` pages de la version à jour |
| `DELETE` | `/api/pages/{idPage}` | Ens. | M | **Fait (règle de l'UC3 : confirmation côté front).** Retirer une page (la question n'est pas supprimée) → `204` |
| `POST` | `/api/cours/{idCours}/versions/{idVersion}/pages/validation` | Ens. | M | **Fait (UC6).** Valider les positions proposées (voir ci-dessous) → `200` pages de la version |

**Insérer une page de quiz (UC3).** Route du dossier de conception. Enseignant connecté et propriétaire du cours,
lu dans la session (jamais dans la requête) ; un cours d'un autre enseignant répond comme un cours inexistant.

```json
{ "idVersion": 7, "numeroPage": 4, "ordre": 0, "idQuiz": 3, "repereTexte": "…fin de la page 4" }
```

- `numeroPage` : page du PDF après laquelle la page s'insère (0 = avant la première, `nbPages` = après la
  dernière) ; `ordre` : rang parmi les pages déjà insérées au même endroit (0 = juste après la page du PDF). Les
  pages de rang supérieur ou égal au même endroit sont décalées de 1.
- `idQuiz` absent : un nouveau quiz est créé (« Quiz n », non noté, 20 s, passage manuel, cours projeté seul).
  Dans tous les cas une question vierge est ajoutée (QCM, énoncé vide, durée du quiz, 1000 points, décroissance,
  sans points partiels).
- `repereTexte` : 300 caractères au plus, espaces normalisés (sert à l'UC6).

Réponse `201`, en-tête `Location: /api/cours/{idCours}/pages/{idPage}` :

```json
{
  "idPage": 12, "idQuiz": 3, "titreQuiz": "Quiz 1", "quizCree": false, "idQuestion": 40,
  "numeroPage": 4, "ordre": 0,
  "pages": [ { "idPage": 9, "numeroPage": 2, "ordre": 0, "type": "QUIZ", "idQuestion": 31, "idQuiz": 3, "titreQuiz": "Quiz 1",
               "idClassement": null, "nomClassement": null,
               "valide": true, "etatProposition": null, "numeroPagePrecedent": null },
             { "idPage": 12, "numeroPage": 4, "ordre": 0, "type": "QUIZ", "idQuestion": 40, "idQuiz": 3, "titreQuiz": "Quiz 1",
               "idClassement": null, "nomClassement": null,
               "valide": true, "etatProposition": null, "numeroPagePrecedent": null } ]
}
```

| Cas (UC3) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Corps incomplet, valeur négative, repère trop long | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. (`champs`) |
| Cours inexistant ou d'un autre enseignant | `404` | `COURS_INTROUVABLE` | Cours introuvable. |
| Cours archivé | `409` | `COURS_ARCHIVE` | Ce cours est archivé : il n'est plus modifiable. |
| Version qui n'est plus la dernière | `409` | `VERSION_PERIMEE` | Une nouvelle version du cours a été importée : rechargez l'éditeur. |
| Emplacement hors du cours | `422` | `EMPLACEMENT_INVALIDE` | Emplacement invalide : rechargez l'éditeur. |
| Quiz inexistant, archivé ou d'un autre cours | `404` | `QUIZ_INTROUVABLE` | Quiz introuvable. |
| Quiz en cours de séance | `409` | `QUIZ_EN_SEANCE` | Ce quiz est en cours de séance : réessayez après sa clôture. |
| Erreur de base de données (rien n'est créé) | `500` | `ERREUR_SERVEUR` | Message générique |

**Insérer une page de classement (UC11).** `POST /api/cours/{idCours}/versions/{idVersion}/pages`, route du
dossier de conception (5.1.14). Même emplacement, même verrou du cours et même transaction que l'UC3 ; la page
affiche pendant la séance le classement projeté (§3.6). Enseignant connecté, propriétaire du cours et du classement,
lu dans la session ; un cours ou un classement d'un autre enseignant répond comme s'il n'existait pas.

```json
{ "numeroPage": 6, "ordre": 0, "idClassement": 2, "repereTexte": "…fin du texte de la page 6" }
```

- `numeroPage`, `ordre`, `repereTexte` : mêmes règles que l'UC3. Le même classement peut être inséré à plusieurs
  endroits (après chaque quiz, par exemple). Seul l'événement `page_classement_inseree` est journalisé (pas une
  action sensible).

Réponse `201`, en-tête `Location: /api/cours/{idCours}/pages/{idPage}` :

```json
{
  "idPage": 13, "idClassement": 2, "nomClassement": "Classement du semestre", "numeroPage": 6, "ordre": 0,
  "pages": [ { "idPage": 12, "numeroPage": 4, "ordre": 0, "type": "QUIZ", "idQuestion": 40, "idQuiz": 3, "titreQuiz": "Quiz 1",
               "idClassement": null, "nomClassement": null,
               "valide": true, "etatProposition": null, "numeroPagePrecedent": null },
             { "idPage": 13, "numeroPage": 6, "ordre": 0, "type": "CLASSEMENT", "idQuestion": null, "idQuiz": null,
               "titreQuiz": null, "idClassement": 2, "nomClassement": "Classement du semestre",
               "valide": true, "etatProposition": null, "numeroPagePrecedent": null } ]
}
```

| Cas (UC11) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Corps incomplet, valeur négative, repère trop long | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. (`champs`) |
| Cours inexistant ou d'un autre enseignant | `404` | `COURS_INTROUVABLE` | Cours introuvable. |
| Cours archivé | `409` | `COURS_ARCHIVE` | Ce cours est archivé : il n'est plus modifiable. |
| Version qui n'est plus la dernière | `409` | `VERSION_PERIMEE` | Une nouvelle version du cours a été importée : rechargez l'éditeur. |
| Emplacement hors du cours | `422` | `EMPLACEMENT_INVALIDE` | Emplacement invalide : rechargez l'éditeur. |
| Classement inexistant ou d'un autre enseignant | `404` | `CLASSEMENT_INTROUVABLE` | Classement introuvable. |
| Erreur de base de données (rien n'est créé) | `500` | `ERREUR_SERVEUR` | Message générique |

**Importer une nouvelle version (UC6).** `POST /api/cours/{idCours}/versions`, `multipart/form-data`, partie
`fichier` (mêmes contrôles que l'UC2). Enseignant connecté, propriétaire du cours. La version suivante du cours est
créée ; le titre ne change pas. Chaque page insérée de la version précédente y est reprise à une position
**proposée** (règle dans DESIGN.md §6), sauf celles d'une question ou d'un quiz archivé. Mêmes questions, mêmes
classements, rien n'est copié ; les anciennes versions et les séances passées ne changent pas.

Réponse `201`, en-tête `Location: /api/cours/{idCours}` (`pages` vide si le cours n'a aucune page insérée) :

```json
{ "idCours": 7, "idVersion": 42, "numeroVersion": 3, "nbPages": 19,
  "pages": [ { "idPage": 310, "numeroPage": 6, "ordre": 0, "type": "QUIZ", "idQuestion": 88, "idQuiz": 12, "titreQuiz": "Quiz 1",
               "idClassement": null, "nomClassement": null,
               "valide": false, "etatProposition": "DEPLACEE", "numeroPagePrecedent": 5 },
             { "idPage": 311, "numeroPage": 12, "ordre": 0, "type": "CLASSEMENT", "idQuestion": null, "idQuiz": null,
               "titreQuiz": null, "idClassement": 4, "nomClassement": "Semestre 5",
               "valide": false, "etatProposition": "A_VERIFIER", "numeroPagePrecedent": 12 } ] }
```

**Valider les positions (UC6).** `POST /api/cours/{idCours}/versions/{idVersion}/pages/validation`, sans corps →
`200`, pages de la version, toutes validées. Un second appel renvoie la même réponse. Pendant l'aperçu, une page se
déplace ou se retire avec `PATCH` et `DELETE /api/pages/{idPage}` ; la déplacer la valide. Tant qu'une position de la
dernière version n'est pas validée, aucun quiz du cours ne se lance (`409` `VERSION_A_VALIDER`, §3.4).

| Cas (UC6) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Fichier absent ou identifiant mal formé | `400` | — | La requête est mal formée. |
| Fichier vide, illisible, trop volumineux ou qui n'est pas un PDF | `422`, `413`, `415` | Comme l'UC2 | Comme l'UC2 |
| Cours inexistant ou d'un autre enseignant | `404` | `COURS_INTROUVABLE` | Cours introuvable. |
| Cours archivé | `409` | `COURS_ARCHIVE` | Ce cours est archivé : il n'est plus modifiable. |
| PDF identique à la version actuelle (import) | `409` | `VERSION_IDENTIQUE` | Ce PDF est déjà la version actuelle du cours. |
| Autre version importée entre-temps | `409` | `VERSION_PERIMEE` | Une nouvelle version du cours a été importée : rechargez l'éditeur. |
| Séance préparée ou en cours sur un quiz du cours (import) | `409` | `QUIZ_EN_SEANCE` | Une séance est en cours : réessayez après sa clôture. |
| Disque ou base en panne (rien n'est créé) | `500` | — | Message générique ; le front affiche « L'import a échoué, réessayez. » |

**PDF d'une version (éditeur E3).** `GET /api/cours/{idCours}/versions/{idVersion}/fichier`, lu par PDF.js pour
l'aperçu, les miniatures et le repère de texte de l'UC3. Enseignant propriétaire seulement ; l'accès des étudiants
viendra avec l'affichage du cours en séance.

- `200`, corps = le PDF, `Content-Type: application/pdf`, `Content-Disposition: inline`,
  `X-Content-Type-Options: nosniff`, `Cache-Control: private`.
- Requêtes `Range` prises en charge (`206 Partial Content`) : PDF.js lit le fichier par tranches.
- `404` `COURS_INTROUVABLE` (cours inexistant ou d'un autre enseignant), `404` `VERSION_INTROUVABLE` (version d'un
  autre cours), `404` `FICHIER_INTROUVABLE` (fichier supprimé par l'administrateur, UC20, ou absent du disque).
- Le chemin enregistré en base est lu dans le dossier de stockage (`STOCKAGE_DOSSIER`) ; un chemin absolu ou avec
  `../` n'est jamais lu.

**Pages d'une version (éditeur E3).** Une page se décrit partout de la même façon (réponse du `POST`, du `GET` et du
`PATCH`) : `{idPage, numeroPage, ordre, type, idQuestion, idQuiz, titreQuiz, idClassement, nomClassement, valide,
etatProposition, numeroPagePrecedent}`, `type` = `QUIZ` ou `CLASSEMENT` (`idQuestion`, `idQuiz` et `titreQuiz` nuls
pour une page de classement ; `idClassement` et `nomClassement` nuls pour une page de quiz). Lire ou paramétrer la
question elle-même relève de l'UC4/UC5 (§3.3). Retirer ou déplacer une page de classement suit les mêmes règles qu'une
page de quiz.

`valide` = `false` tant que l'enseignant n'a pas validé la position proposée à l'import d'une version (UC6).
`etatProposition` vaut alors `INCHANGEE`, `DEPLACEE` ou `A_VERIFIER`, et `numeroPagePrecedent` donne le numéro de page
dans la version précédente ; les deux sont nuls quand la position est validée.

- `GET /api/cours/{idCours}/versions/{idVersion}/pages` → `200` tableau dans l'ordre (page du PDF, puis rang). Toute
  version du cours se lit. `404` `COURS_INTROUVABLE` (cours inexistant ou d'un autre enseignant),
  `404` `VERSION_INTROUVABLE` (version d'un autre cours).
- `DELETE /api/pages/{idPage}` → `204`. La question et le quiz sont conservés, même si le quiz n'a plus de page. Les
  pages restées au même endroit sont renumérotées (rangs 0, 1, 2…). Action sensible journalisée. Le front demande
  une confirmation avant l'appel.
- `PATCH /api/pages/{idPage}` `{numeroPage, ordre}` → `200` pages de la version à jour. `ordre` est le rang parmi les
  autres pages déjà à cet endroit (de 0 à leur nombre) ; l'ancien et le nouvel endroit sont renumérotés. La page
  déplacée est validée (UC6), pas les autres.

| Cas (retirer, déplacer) | Statut | `code` |
|---|---|---|
| Page inexistante ou d'un cours d'un autre enseignant | `404` | `PAGE_INTROUVABLE` |
| Cours archivé | `409` | `COURS_ARCHIVE` |
| Page d'une version qui n'est plus la dernière | `409` | `VERSION_PERIMEE` |
| Page d'un quiz en cours de séance (ses questions changeraient de position) | `409` | `QUIZ_EN_SEANCE` |
| Emplacement hors du cours (`PATCH`) | `422` | `EMPLACEMENT_INVALIDE` |
| Corps incomplet ou négatif (`PATCH`) | `400` | `REQUETE_INVALIDE` |

### 3.3 Quiz et questions (`quiz`) : UC4, UC5, UC13, UC14

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `GET` | `/api/cours/{idCours}/quiz` | Ens. | M | **Fait (UC3, dialogue de choix de E3).** Quiz non archivés du cours, avec ou sans page : `[{idQuiz, titre}]`, par création ; `404` `COURS_INTROUVABLE` |
| `POST` | `/api/cours/{idCours}/quiz` | Ens. | M | Créer un quiz `{titre, estNote, dureeParDefautSec, passageAutomatique, delaiPassageAutoSec, affichageCours}` → `201` |
| `GET` | `/api/quiz/{idQuiz}` | Ens. | M | Quiz avec ses questions **et** les réponses attendues (vue éditeur E3) + indicateur « prêt à lancer » |
| `PATCH` | `/api/quiz/{idQuiz}` | Ens. | M | Modifier le quiz (titre, durée) ; `409` si une séance est en cours. Le déroulé a sa route (UC14) |
| `GET` | `/api/quiz/{idQuiz}/deroule` | Ens. | S | **Fait (UC14).** Déroulé du quiz et écrans de toutes ses questions, pour remplir E3 (détail ci-dessous) |
| `PUT` | `/api/quiz/{idQuiz}/deroule` | Ens. | S | **Fait (UC14).** Mode noté, passage, affichage du cours et écrans intermédiaires, en une requête (détail ci-dessous) |
| `DELETE` | `/api/quiz/{idQuiz}` | Ens. | M | Archiver le quiz → `204` |
| `POST` | `/api/quiz/{idQuiz}/questions` | Ens. | M | Créer une question (voir exemple ci-dessous) → `201` |
| `PUT` | `/api/questions/{idQuestion}` | Ens. | M | Remplacer une question ; `409` si verrouillée |
| `GET` | `/api/questions/{idQuestion}/bareme` | Ens. | M | **Fait (UC13).** Barème et durée actuels, pour remplir le formulaire de E3 (détail ci-dessous) |
| `PUT` | `/api/questions/{idQuestion}/bareme` | Ens. | M | **Fait (UC13).** Barème et durée de la question (détail ci-dessous) ; modifiable hors séance, même verrouillée |
| `GET` | `/api/quiz/{idQuiz}/duree` | Ens. | M | **Fait (UC5).** Durée par défaut du quiz et durée effective de chaque question, pour remplir E3 (détail ci-dessous) |
| `PUT` | `/api/quiz/{idQuiz}/duree` | Ens. | M | **Fait (UC5).** Durée par défaut du quiz (détail ci-dessous) ; modifiable hors séance |
| `DELETE` | `/api/questions/{idQuestion}` | Ens. | M | **Fait (éditeur E3).** Archiver une question et retirer sa page de la dernière version → `204` (détail ci-dessous) |
| `GET` | `/api/questions/{idQuestion}/contenu` | Ens. | M | **Fait (UC4).** Type, énoncé, réponses attendues et image actuels, pour remplir l'éditeur E3 (détail ci-dessous) |
| `PUT` | `/api/questions/{idQuestion}/contenu` | Ens. | M | **Fait (UC4).** Choisir le type et saisir le contenu d'une question en une requête (détail ci-dessous) |
| `POST` | `/api/images` | Ens. | S | **Fait (UC4).** Téléverser l'image d'une question (PNG, JPEG, WebP, 2 Mo) → `201`, image orpheline jusqu'à l'enregistrement du contenu |
| `GET` | `/api/images/{idImage}` | Ens. | S | **Fait (UC4).** Fichier de l'image, pour l'aperçu de E3 (propriétaire seulement) |
| `POST` | `/api/motifs/test` | Ens. | S | **Fait (UC4).** Tester un motif sur un exemple `{motif, modeMotif, exemple}` → `{correspond}` ; aucune écriture |

Exemple de création d'une question QCM :

```json
{
  "type": "QCM",
  "enonce": "Quel protocole sert à l'annuaire de l'IUT ?",
  "dureeSec": 20,
  "bareme": { "pointsMax": 1000, "decroissanceTemps": true, "pointsPartiels": false },
  "propositions": [
    { "libelle": "LDAP", "estCorrecte": true },
    { "libelle": "SMTP", "estCorrecte": false }
  ],
  "ecransIntermediaires": [
    { "type": "BONNE_REPONSE", "delaiApresClotureSec": 0 },
    { "type": "CLASSEMENT", "delaiApresClotureSec": 5 }
  ]
}
```

Pour `POINTS_A_RELIER`, `propositions` est remplacé par `paires: [{gauche, droite}]` ; pour `REPONSE_LIBRE`, par
`motifs: [{motif, mode: "SIMPLE" | "REGEX"}]`.

**Fait (UC4) : `PUT /api/questions/{idQuestion}/contenu`**, choisir le type d'une question et saisir son contenu
(écran E3, éléments 5, 6, 7, 13 et 18, bouton « Enregistrer »). Enseignant connecté, propriétaire du cours de la
question, jeton CSRF. Tout le contenu est envoyé en une requête et remplace le précédent (tout ou rien) :

```json
{ "type": "QCM", "enonce": "Quel protocole sert à l'annuaire de l'IUT ?",
  "propositions": [ { "libelle": "LDAP", "estCorrecte": true }, { "libelle": "SMTP", "estCorrecte": false } ],
  "idImage": 31 }
```

| Champ | Contenu *(bornes proposées par le dossier, à valider avec le client)* |
|---|---|
| `type` | `QCM`, `POINTS_A_RELIER` ou `REPONSE_LIBRE`, obligatoire |
| `enonce` | Texte de 1 000 caractères au plus ; vide accepté pour un brouillon |
| `propositions` | `QCM` : 0 à 10 `{libelle, estCorrecte, idImage}`, libellé de 1 à 500 caractères, sans doublon (casse ignorée) ; `idImage` facultatif : image téléversée par `POST /api/images` qui illustre la proposition (ticket 145), une seule proposition par image, distincte de celle de la question (`422` sinon). Une proposition a du texte, une image, ou les deux : le libellé peut être vide ou absent **seulement** avec une `idImage` (la réponse renvoie alors `"libelle": ""`), et le doublon de texte ne se contrôle que sans image ; le rang est l'ordre de la liste |
| `paires` | `POINTS_A_RELIER` : 0 à 10 `{elementGauche, elementDroit, idImageGauche, idImageDroite}`, éléments de 1 à 300 caractères, aucun élément gauche ni droit en double ; `idImageGauche` et `idImageDroite` facultatifs (ticket 145), mêmes règles que l'image d'une proposition : un élément a du texte, une image, ou les deux, une image n'illustre qu'un élément, et le doublon de texte ne se contrôle qu'entre éléments sans image. La réponse donne `imageGauche` et `imageDroite` (`{idImage, url, largeur, hauteur}` ou `null`) |
| `motifs` | `REPONSE_LIBRE` : 0 à 20 `{motif, modeMotif}`, motif de 1 à 500 caractères, `modeMotif` `SIMPLE` ou `REGEX` ; une expression régulière doit compiler (moteur RE2/J à temps linéaire) |
| `idImage` | Image téléversée par `POST /api/images`, ou `null`/absent pour retirer l'image |

Seule la liste du type choisi est acceptée : une liste d'un autre type non vide est refusée (`422`). Les textes sont
enregistrés sans les espaces autour. Changer de type supprime le contenu de l'ancien type (le front demande une
confirmation) ; passer en `REPONSE_LIBRE` remet les points partiels du barème à faux (`pointsPartielsDesactives`).
Une question incomplète est enregistrée comme brouillon : `complete` vaut `false`, `manques` dit ce qui manque, et le
lancement du quiz est refusé (`422 QUIZ_INCOMPLET`, UC7). Complète si : énoncé non vide, et 2 propositions dont une
bonne (`QCM`), 2 paires (`POINTS_A_RELIER`) ou 1 motif (`REPONSE_LIBRE`).

`200`, avec `Cache-Control: no-store` (la réponse contient les bonnes réponses, réservées à l'enseignant) :

```json
{ "idQuestion": 40, "idQuestionRemplacee": null, "type": "QCM", "enonce": "Quel protocole sert à l'annuaire de l'IUT ?",
  "verrouillee": false,
  "propositions": [ { "idProposition": 91, "libelle": "LDAP", "estCorrecte": true, "rang": 1,
                      "image": { "idImage": 32, "url": "/api/images/32", "largeur": 600, "hauteur": 400 } },
                    { "idProposition": 92, "libelle": "SMTP", "estCorrecte": false, "rang": 2, "image": null } ],
  "paires": [], "motifs": [],
  "image": { "idImage": 31, "url": "/api/images/31", "largeur": 1200, "hauteur": 800 },
  "complete": true, "manques": [], "pointsPartielsDesactives": false }
```

Route idempotente : un contenu et une image identiques à ceux enregistrés n'écrivent rien (les identifiants des
lignes ne changent pas) et ne dupliquent rien. **Question verrouillée** (déjà jouée) : le serveur crée une copie non
verrouillée avec le nouveau contenu, le même barème, la même durée et les mêmes écrans intermédiaires ; la copie
remplace l'ancienne dans la page de quiz de la dernière version du cours, l'ancienne est archivée avec ses réponses
et son image. La réponse donne alors le nouvel `idQuestion` et l'ancien dans `idQuestionRemplacee` : E3 recharge la
page. Si la copie garde la même image (de la question ou d'une proposition), elle en reçoit sa propre copie (nouveau
fichier, nouvel `idImage`). Une image
remplacée ou retirée redevient orpheline (supprimée plus tard par l'administration, UC19/UC20).

**Fait (UC4) : `GET /api/questions/{idQuestion}/contenu`**, lire le contenu actuel pour remplir l'éditeur E3 quand
l'enseignant sélectionne une page de quiz. `200`, même réponse que le `PUT` (`idQuestionRemplacee` nul,
`pointsPartielsDesactives` faux) ; `verrouillee: true` permet au front d'avertir avant une modification (« Cette
question a déjà été jouée : vos modifications créeront une nouvelle version… »). Lecture seule, `404` dans les mêmes
cas que le `PUT`.

| Cas (UC4, contenu) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Type absent (`champs.type`), élément de liste nul, `estCorrecte` ou `modeMotif` absent | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| JSON illisible, type ou mode inconnu | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Question inexistante, archivée, d'un quiz ou d'un cours archivé, ou d'un autre enseignant | `404` | `QUESTION_INTROUVABLE` | Question introuvable : rechargez l'éditeur. |
| Image inexistante, d'un autre enseignant ou dont le fichier a été supprimé | `404` | `IMAGE_INTROUVABLE` | Image introuvable : ajoutez-la à nouveau. |
| Une séance du quiz est lancée et pas terminée | `409` | `QUIZ_EN_SEANCE` | Ce quiz est en cours de séance : réessayez après sa clôture. |
| Image (de la question, d'une proposition ou d'un élément à relier) qui illustre déjà une autre question ou une réponse d'une autre question | `409` | `IMAGE_DEJA_RATTACHEE` | Cette image illustre déjà une autre question. |
| Énoncé, libellé ou élément trop long ou vide, trop d'éléments, doublon, liste d'un autre type (`champs` désigne la valeur : `propositions[3].libelle`, `propositions[10]` pour une onzième proposition, `paires` pour une liste d'un autre type…) | `422` | `CONTENU_INVALIDE` | Message propre à la règle, par exemple « 10 propositions au plus. » |
| Expression régulière qui ne compile pas (`champs['motifs[0].motif']`) | `422` | `MOTIF_INVALIDE` | Ce motif n'est pas une expression régulière valide. |
| Base ou disque en panne (contenu inchangé) | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « L'enregistrement a échoué, réessayez. » |

La ligne du quiz est verrouillée pendant l'enregistrement (`SELECT … FOR UPDATE`), comme pour le barème et le
lancement d'une séance. L'enregistrement est tracé dans les logs (`contenu_question_defini` : identifiants, type,
nombre d'éléments, complétude), sans ligne dans `journal_evenement` ni aucun texte saisi.

**Fait (UC4) : `POST /api/images`** (`multipart/form-data`, champ `fichier`), au dépôt d'un fichier dans l'élément 18
de E3. Le type réel est lu dans l'en-tête du fichier, jamais dans son extension ; l'image est décodée, réduite à
1 920 px de large au plus en gardant ses proportions (réenregistrée en JPEG si elle l'était, sinon en PNG), rangée
hors de l'espace public et enregistrée sans question. `201`, `Location: /api/images/{idImage}` :

```json
{ "idImage": 31, "typeMime": "image/png", "tailleOctets": 48213, "largeur": 1200, "hauteur": 800,
  "url": "/api/images/31" }
```

Action sensible (import de fichier) : `image_televersee` est écrite dans `journal_evenement` (cible `idImage`,
`typeMime`, `tailleOctets`) seulement si le téléversement réussit ; un refus est tracé dans les logs
(`image_refusee`). Une image jamais rattachée reste orpheline.

| Cas (UC4, image) | Statut | `code` | `error` |
|---|---|---|---|
| Fichier absent | `400` | — | La requête est mal formée. |
| Fichier de plus de 2 Mo | `413` | `IMAGE_TROP_VOLUMINEUSE` | L'image dépasse 2 Mo. |
| Type réel autre que PNG, JPEG ou WebP (SVG, GIF…) | `415` | `IMAGE_TYPE_INVALIDE` | Formats acceptés : PNG, JPEG ou WebP. |
| Fichier vide, corrompu, sans dimensions ou de plus de 25 millions de pixels (`champs.fichier`) | `422` | `IMAGE_ILLISIBLE` | L'image est illisible. |
| Disque ou base en panne (rien n'est créé) | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « L'envoi de l'image a échoué, réessayez. » |

**Fait (UC4) : `GET /api/images/{idImage}`**, le fichier avec son type réel, `Cache-Control: private` et
`X-Content-Type-Options: nosniff`, pour l'aperçu de E3. Enseignant propriétaire seulement : `404`
`IMAGE_INTROUVABLE` pour une image inexistante, d'un autre enseignant ou dont le fichier a été supprimé. Pendant la
séance, les étudiants et l'écran projeté lisent l'image par la route publique ci-dessous (ticket 146).

**Fait (UC4) : `POST /api/motifs/test`**, « test d'un exemple » de l'élément 13 de E3, sans écriture :
`{ "motif": "t[cr]p", "modeMotif": "REGEX", "exemple": "TCP" }` → `200` `{ "correspond": true }`. L'exemple est
normalisé comme une réponse d'étudiant (espaces autour retirés, espaces multiples réduits, minuscules). `400`
`REQUETE_INVALIDE` si `modeMotif` ou `exemple` manque ou si l'exemple dépasse 1 000 caractères ; `422`
`CONTENU_INVALIDE` motif vide ou de plus de 500 caractères, `MOTIF_INVALIDE` expression qui ne compile pas
(`champs.motif`).

**Fait (UC5) : `PUT /api/quiz/{idQuiz}/duree`**, définir la durée par défaut du quiz (écran E3, élément 8, bouton
« Enregistrer »). Enseignant connecté, propriétaire du cours du quiz, jeton CSRF :

```json
{ "dureeParDefautSec": 30 }
```

| Champ | Contenu |
|---|---|
| `dureeParDefautSec` | Entier de 10 à 600, obligatoire : durée maximale de réponse des questions qui n'ont pas la leur *(mêmes bornes que la durée d'une question, à valider avec le client)* |

La durée **propre** d'une question se règle avec son barème (`PUT /api/questions/{idQuestion}/bareme`, champ
`dureeSec`, UC13) : une question qui a la sienne la garde. `200`, la durée enregistrée et la durée effective de
chaque question non archivée du quiz (par identifiant), pour l'aperçu de E3 ; route idempotente (la même durée
n'écrit rien) :

```json
{ "idQuiz": 7, "dureeParDefautSec": 30,
  "questions": [ { "idQuestion": 12, "dureeSec": null, "dureeEffectiveSec": 30 },
                 { "idQuestion": 13, "dureeSec": 45, "dureeEffectiveSec": 45 } ],
  "modifiable": true }
```

`dureeSec` est la durée propre de la question (`null` : elle reprend celle du quiz), `dureeEffectiveSec` la durée
appliquée en séance. `modifiable` vaut `false` quand une séance du quiz est lancée et pas terminée : un
enregistrement recevrait `409`.

**En séance.** Au lancement (UC7), la durée effective de chaque question jouée est copiée dans `seance_question`.
L'échéance d'une question ouverte vaut son heure d'ouverture plus cette durée, sur l'horloge du serveur ; elle part
dans `…/question` et `…/etat` pour le décompte de E5 et E8, la question se ferme seule à l'échéance et une réponse
reçue après est refusée (`409 HORS_DELAI`, UC9). Changer la durée ensuite ne touche ni la séance en cours (refusé,
`409`) ni les séances passées.

**Fait (UC5) : `GET /api/quiz/{idQuiz}/duree`**, lire la durée actuelle pour remplir le formulaire de E3 à
l'ouverture de l'éditeur. `200`, même réponse que le `PUT` ; un quiz en séance se lit (`modifiable: false`, le front
grise « Enregistrer »). Lecture seule : ni verrou ni trace. Erreurs : `401` pas connecté, `400` identifiant qui
n'est pas un nombre, `404` `QUIZ_INTROUVABLE` dans les mêmes cas que le `PUT`.

| Cas (UC5) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Durée absente ou `null` (`champs.dureeParDefautSec`) | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| JSON illisible ou valeur qui n'est pas un entier | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Quiz inexistant, archivé, d'un cours archivé ou d'un autre enseignant | `404` | `QUIZ_INTROUVABLE` | Quiz introuvable : rechargez l'éditeur. |
| Une séance du quiz est lancée et pas terminée (`PREPAREE` ou `EN_COURS`) | `409` | `QUIZ_EN_SEANCE` | Ce quiz est en cours de séance : réessayez après sa clôture. |
| Durée hors bornes (`champs.dureeParDefautSec`) | `422` | `DUREE_INVALIDE` | La durée va de 10 s à 10 min. |
| Base en panne (durée inchangée) | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « L'enregistrement a échoué, réessayez. » |

La ligne du quiz est verrouillée pendant l'enregistrement (`SELECT … FOR UPDATE`), comme pour le barème et le
lancement d'une séance : un enregistrement envoyé pendant un lancement attend sa fin, puis reçoit `409`. Ce n'est pas
une action sensible : événement `duree_quiz_definie` dans les logs seulement (identifiant du quiz, durée, modifiée ou
non, nombre de questions qui reprennent la durée du quiz).

**Fait (éditeur E3) : `DELETE /api/questions/{idQuestion}`**, supprimer une question depuis l'éditeur (le front
demande une confirmation avant l'appel). Enseignant connecté, propriétaire du cours de la question, jeton CSRF.
`204` sans corps. La question est **archivée** (`archivee = true`), jamais effacée : ses réponses passées, les séances
qui l'ont jouée (`seance_question`) et les versions passées du cours la référencent encore. Une question verrouillée
(déjà jouée) s'archive comme une autre.

- La page qui la présente dans la **dernière** version du cours est retirée et les pages restées au même endroit sont
  renumérotées (rangs 0, 1, 2…), comme `DELETE /api/pages/{idPage}` ; le cours est alors marqué modifié. Les versions
  passées gardent leurs pages, comme pour la copie d'une question verrouillée (UC4).
- Son contenu et ses images (celle de la question, celles des réponses) restent rattachés à la question archivée,
  comme pour une question remplacée par sa copie.
- Le quiz est conservé, même s'il n'a plus de question.
- Action sensible journalisée (`question_archivee`), sans donnée personnelle.
- Lignes du cours puis du quiz verrouillées (`SELECT … FOR UPDATE`) : un archivage envoyé pendant le lancement d'une
  séance attend sa fin, puis reçoit `409`.

| Cas (archiver une question) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Identifiant qui n'est pas un nombre | `400` | — | La requête est mal formée. |
| Question inexistante, déjà archivée, d'un quiz ou d'un cours archivé, ou d'un autre enseignant | `404` | `QUESTION_INTROUVABLE` | Question introuvable : rechargez l'éditeur. |
| Une séance du quiz est lancée et pas terminée (`PREPAREE` ou `EN_COURS`) | `409` | `QUIZ_EN_SEANCE` | Ce quiz est en cours de séance : réessayez après sa clôture. |

**Fait (UC13) : `PUT /api/questions/{idQuestion}/bareme`**, paramétrer le barème et la durée d'une question
(écran E3, éléments 8 et 12, bouton « Enregistrer »). Enseignant connecté, propriétaire du cours de la question,
jeton CSRF. Les quatre valeurs sont envoyées et enregistrées ensemble (tout ou rien) :

```json
{ "pointsMax": 1000, "decroissanceTemps": true, "pointsPartiels": false, "dureeSec": 20 }
```

| Champ | Contenu |
|---|---|
| `pointsMax` | Entier de 0 à 2 000, obligatoire *(bornes à valider avec le client ; 0 = question d'échauffement)* |
| `decroissanceTemps` | Booléen, obligatoire : les points baissent avec le temps de réponse (DESIGN.md §3.2) |
| `pointsPartiels` | Booléen, obligatoire ; toujours `false` pour une `REPONSE_LIBRE` (tout ou rien) |
| `dureeSec` | Entier de 10 à 600, ou `null`/absent pour reprendre la durée par défaut du quiz *(bornes à valider)* |

`200`, le barème enregistré, pour l'aperçu de E3 (élément 4). Route idempotente : renvoyer les mêmes valeurs ne
change rien.

```json
{ "idQuestion": 12, "pointsMax": 1000, "decroissanceTemps": true, "pointsPartiels": false, "dureeSec": null,
  "dureeEffectiveSec": 20, "pointsMinimumJuste": 500, "modifiable": true }
```

`dureeEffectiveSec` est la durée appliquée en séance (celle de la question, sinon celle du quiz) ;
`pointsMinimumJuste` les points d'une réponse juste à la dernière milliseconde (`pointsMax / 2` avec décroissance,
`pointsMax` sans). L'aperçu affiche par exemple « Réponse juste : de 1 000 à 500 points, 20 s » sans refaire le calcul.
`modifiable` vaut `false` quand une séance du quiz est lancée et pas terminée : un enregistrement recevrait `409`.
`dureeSec` absent : la question reprend la durée du quiz.

**Fait (UC13) : `GET /api/questions/{idQuestion}/bareme`**, lire le barème actuel pour remplir le formulaire de E3
(éléments 8 et 12) quand l'enseignant sélectionne une page de quiz, avant « Enregistrer ». `200`, même réponse que le
`PUT` ; une question d'un quiz en séance se lit (`modifiable: false`, le front grise « Enregistrer »). Lecture seule :
ni verrou ni trace. Erreurs : `401` pas connecté, `400` identifiant qui n'est pas un nombre, `404`
`QUESTION_INTROUVABLE` dans les mêmes cas que le `PUT`.

| Cas (UC13) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Champ obligatoire absent (`champs.<champ>`) | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| JSON illisible ou valeur qui n'est pas un entier ou un booléen | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Question inexistante, archivée, d'un quiz ou d'un cours archivé, ou d'un autre enseignant | `404` | `QUESTION_INTROUVABLE` | Question introuvable : rechargez l'éditeur. |
| Une séance du quiz est lancée et pas terminée (`PREPAREE` ou `EN_COURS`) | `409` | `QUIZ_EN_SEANCE` | Ce quiz est en cours de séance : réessayez après sa clôture. |
| Points maximum hors bornes (`champs.pointsMax`) | `422` | `BAREME_INVALIDE` | Les points maximum vont de 0 à 2 000. |
| Points partiels pour une réponse libre (`champs.pointsPartiels`) | `422` | `BAREME_INVALIDE` | Pas de points partiels pour une réponse libre. |
| Durée hors bornes (`champs.dureeSec`) | `422` | `DUREE_INVALIDE` | La durée va de 10 s à 10 min. |
| Base en panne (barème inchangé) | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « L'enregistrement a échoué, réessayez. » |

Le barème reste modifiable entre deux séances, même quand la question est verrouillée (seuls l'énoncé et les
réponses attendues le sont). La ligne du quiz est verrouillée pendant l'enregistrement (`SELECT … FOR UPDATE`), comme
pendant le lancement d'une séance : un enregistrement envoyé pendant un lancement attend sa fin, puis reçoit `409`.

**Fait (UC14) : `PUT /api/quiz/{idQuiz}/deroule`**, configurer le déroulé du quiz (écran E3, éléments 14 à 17,
bouton « Enregistrer »). Enseignant connecté, propriétaire du cours du quiz, jeton CSRF. Les réglages du quiz et les
écrans des questions modifiées partent en une requête, contrôlée puis enregistrée en tout ou rien :

```json
{ "estNote": false, "passageAutomatique": true, "delaiPassageAutoSec": 15, "affichageCours": "PROJETE_SEUL",
  "ecransParQuestion": [
    { "idQuestion": 12, "ecrans": [
      { "typeEcran": "BONNE_REPONSE", "rang": 1, "delaiApresClotureSec": 0 },
      { "typeEcran": "REPARTITION", "rang": 2, "delaiApresClotureSec": 3, "parametres": { "afficherPourcentages": true } },
      { "typeEcran": "CLASSEMENT", "rang": 3, "delaiApresClotureSec": 8, "parametres": { "nbLignes": 5 } } ] } ] }
```

| Champ | Contenu *(bornes proposées par le dossier, à valider avec le client)* |
|---|---|
| `estNote` | Booléen, obligatoire ; un quiz noté impose la connexion LDAP des étudiants (UC15) |
| `passageAutomatique` | Booléen, obligatoire ; manuel par défaut |
| `delaiPassageAutoSec` | Entier de 3 à 60, obligatoire en automatique, absent ou `null` en manuel ; compté depuis la clôture de la question |
| `affichageCours` | `PROJETE_SEUL` (défaut) ou `AUSSI_ETUDIANTS`, obligatoire (« Points à clarifier », point 8) |
| `ecransParQuestion` | Facultatif, 50 questions au plus ; une question absente garde ses écrans, une liste `ecrans` vide les retire |
| `ecrans` | 0 à 3 écrans `BONNE_REPONSE`, `REPARTITION`, `CLASSEMENT`, chacun au plus une fois ; rangs 1, 2, 3 sans trou ; délai après la clôture de 0 à 30 s, strictement croissant avec le rang |
| `parametres` | Facultatif : `REPARTITION` `{afficherPourcentages}` (booléen, vrai par défaut) ; `CLASSEMENT` `{nbLignes}` (3 à 10, 5 par défaut) ; `BONNE_REPONSE` aucun ; toute autre clé est refusée. Les valeurs par défaut sont enregistrées |

En passage automatique, le délai doit dépasser d'au moins 3 s le dernier écran de **chaque** question du quiz
(envoyée ou non), pour que cet écran reste visible. Une question créée par l'UC3 reçoit les écrans de la maquette :
« Bonne réponse » à la clôture et « Répartition » 3 s après.

`200`, le déroulé enregistré et les écrans des questions envoyées ; route idempotente (des écrans inchangés ne sont
pas réécrits) :

```json
{ "idQuiz": 7, "estNote": false, "passageAutomatique": true, "delaiPassageAutoSec": 15,
  "affichageCours": "PROJETE_SEUL",
  "ecransParQuestion": [ { "idQuestion": 12, "ecrans": [
    { "typeEcran": "BONNE_REPONSE", "rang": 1, "delaiApresClotureSec": 0, "parametres": {} } ] } ],
  "modeModifie": false, "modifiable": true }
```

`modeModifie` vaut `true` si le mode noté a changé : c'est une action sensible, `mode_quiz_modifie` est écrit dans
`journal_evenement` (cible `idQuiz`, `ancienMode` et `nouveauMode` `NOTE`/`NON_NOTE`). Les autres réglages sont tracés
dans les logs seulement (`deroule_parametre` : identifiants, passage, affichage, nombre d'écrans par question). Le
mode est copié dans la séance à son lancement : le changer entre deux séances ne touche pas les séances passées.

**Fait (UC14) : `GET /api/quiz/{idQuiz}/deroule`**, lire le déroulé et les écrans de **toutes** les questions non
archivées du quiz (par identifiant) à l'ouverture de E3. `200`, même forme que le `PUT` (`modeModifie` faux) ; un
quiz en séance se lit avec `modifiable: false` (E3 grise les éléments 14 à 17). Lecture seule, ni verrou ni trace.
Erreurs : `401`, `400` identifiant qui n'est pas un nombre, `404` `QUIZ_INTROUVABLE`.

| Cas (UC14) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Champ obligatoire absent, élément de liste nul, plus de 50 questions (`champs.<chemin>`) | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| JSON illisible, valeur qui n'est pas un booléen ou un entier (`"estNote": "oui"`, `7.5`) | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Quiz inexistant, archivé, d'un cours archivé ou d'un autre enseignant | `404` | `QUIZ_INTROUVABLE` | Quiz introuvable : rechargez l'éditeur. |
| Question absente du quiz ou archivée | `404` | `QUESTION_INTROUVABLE` | Question introuvable : rechargez l'éditeur. |
| Une séance du quiz est lancée et pas terminée (`PREPAREE` ou `EN_COURS`) | `409` | `QUIZ_EN_SEANCE` | Ce quiz est en cours de séance : réessayez après sa clôture. |
| Délai de passage hors bornes, absent en automatique ou présent en manuel ; affichage inconnu (`champs.delaiPassageAutoSec`, `champs.affichageCours`) | `422` | `DEROULE_INVALIDE` | Le délai de passage va de 3 à 60 s. |
| Écran en double, type inconnu, rang ou délai invalide, paramètres invalides, question en double (`champs['ecransParQuestion[0].ecrans[1].delaiApresClotureSec']`…) | `422` | `ECRANS_INVALIDES` | Écrans intermédiaires invalides : vérifiez l'ordre et les délais. |
| Passage automatique trop court pour un dernier écran (`champs.delaiPassageAutoSec`) | `422` | `DEROULE_INCOHERENT` | Le passage automatique doit laisser 3 s au dernier écran (au moins 11 s). |
| Base en panne (déroulé inchangé) | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « L'enregistrement a échoué, réessayez. » |

La ligne du quiz est verrouillée pendant l'enregistrement (`SELECT … FOR UPDATE`), comme pour le barème et le
lancement d'une séance : un déroulé ne change jamais pendant qu'une séance démarre.

### 3.4 Séances, côté enseignant (`seance`) : UC7, UC14

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `POST` | `/api/quiz/{idQuiz}/sessions` | Ens. | M | **Fait (UC7).** Lancer une séance (corps facultatif `{autoriserIdentiteNonVerifiee}`) → `201`, `Location: /api/sessions/{idSession}` |
| `GET` | `/api/sessions/ouverte` | Ens. | M | **Fait (UC7).** La séance non terminée de l'enseignant, à reprendre ou à terminer ; `404` s'il n'y en a pas |
| `GET` | `/api/sessions/{idSession}` | Ens. | M | **Fait (UC7).** État de la séance (E5) |
| `POST` | `/api/sessions/{idSession}/questions/suivante` | Ens. | M | **Fait (UC7).** Ouvre la question suivante (la première après le lancement) ; après la dernière, termine la séance |
| `POST` | `/api/sessions/{idSession}/questions/courante/cloture` | Ens. | M | **Fait (UC7).** Clôt la question en cours avant la fin du temps |
| `POST` | `/api/sessions/{idSession}/cloture` | Ens. | M | **Fait (UC7).** Termine la séance ; le lien et le QR code ne valent plus rien |
| `POST` | `/api/sessions/{idSession}/identites-non-verifiees` | Ens. | S | **Fait (UC15).** Autorise l'entrée « identité non vérifiée » quand l'annuaire ne répond pas, ou retire l'autorisation : `{autorise}` (booléen obligatoire) → `200`, état de la séance |

#### Lancer et dérouler une séance (UC7)

Toutes ces routes répondent avec `Cache-Control: no-store` (le code d'accès est secret) et sont réservées à
l'enseignant propriétaire. Les `POST` du déroulement n'ont pas de corps et renvoient l'état à jour (`200`).

**Lancement.** `201` :

```json
{
  "idSession": 7, "idQuiz": 3, "titre": "Quiz du chapitre 3", "statut": "PREPAREE", "modeNote": false,
  "nbQuestions": 3, "codeAcces": "q7Vb0m3yR1c8Xk2LdT9aZw",
  "lienAcces": "http://localhost:5173/rejoindre/q7Vb0m3yR1c8Xk2LdT9aZw",
  "qrCode": "iVBORw0KGgo…", "dateLancement": "2026-11-25T14:00:00+01:00"
}
```

- La séance présente la **dernière version** du cours. Ses questions sont les pages de quiz de ce quiz dans cette
  version, triées par page du PDF puis par ordre ; `position` est leur rang (1 pour la première).
- `lienAcces` = `<FRONT_URL>/rejoindre/<codeAcces>` ; `qrCode` est une image PNG en base64
  (`data:image/png;base64,…`), produite par l'application. Il n'y a pas de route séparée pour le QR code.
- Les questions lancées sont verrouillées (`question.verrouillee`). Une seule séance ouverte par enseignant.

**État** (`GET` et réponses des `POST`). Les champs sans valeur sont absents :

```json
{
  "idSession": 7, "idQuiz": 3, "titre": "Quiz du chapitre 3", "statut": "EN_COURS", "modeNote": false,
  "identiteNonVerifieeAutorisee": false, "nbQuestions": 3, "position": 1, "codeAcces": "…", "lienAcces": "…", "qrCode": "…",
  "dateLancement": "2026-11-25T14:00:00+01:00", "connectes": 24, "questionOuverte": true,
  "question": { "idQuestion": 12, "position": 1, "type": "QCM", "enonce": "…", "dureeSec": 20,
    "echeance": "2026-11-25T14:01:20+01:00", "choixMultiple": false,
    "propositions": [ { "idProposition": 41, "libelle": "LDAP" } ] },
  "tempsRestantMs": 14200,
  "repartition": { "idQuestion": 12, "total": 9, "propositions": [ { "idProposition": 41, "nombre": 9 } ] }
}
```

- `question` a la forme de `GET /api/public/sessions/{codeAcces}/etat` (UC9) : sans aucune réponse attendue.
- `correction` (même forme que le message `…/correction` ci-dessous) n'est présente qu'une fois la question close.
- `prochainPassage` (UC14) : en passage automatique, après la clôture, date d'ouverture de la question suivante, pour
  le décompte de E5. Absent en manuel, pendant une question, et après un redémarrage du serveur (les tâches sont en
  mémoire) : l'enseignant continue alors avec « Suivant ».
- `identiteNonVerifieeAutorisee` (UC15) : toujours présent, toujours faux dans un quiz non noté.
- Séance terminée : `statut = CLOTUREE`, `dateCloture`, plus de `lienAcces` ni de `qrCode`.

| Cas (UC7) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Quiz inexistant ou archivé | `404` | — | Ce quiz n'existe pas ou a été supprimé. |
| Quiz ou séance d'un autre enseignant, jeton CSRF absent | `403` | — | Action non autorisée. |
| Position de page à valider dans la dernière version du cours (UC6), contrôlée avant les questions | `409` | `VERSION_A_VALIDER` | Validez d'abord la position des quiz dans la nouvelle version du cours. |
| Quiz sans page de question, ou question incomplète (au lancement ou à son ouverture) | `422` | `QUIZ_INCOMPLET` | Le quiz contient une question incomplète (page 6). Complétez-la avant de lancer. |
| Séance déjà ouverte | `409` | `SESSION_DEJA_OUVERTE` | Une session est déjà ouverte pour le cours « … ». La reprendre ou la terminer ? |
| Quiz noté, annuaire indisponible, sans autorisation | `409` | `ANNUAIRE_INDISPONIBLE` | L'annuaire de l'IUT est indisponible. Autoriser l'entrée en identité non vérifiée ? |
| QR code, code d'accès, base ou canal temps réel en panne (aucune séance créée) | `500` | — | Message générique ; le front affiche « Le lancement a échoué, réessayez. » |
| Séance inexistante | `404` | `SEANCE_INTROUVABLE` | Cette séance n'existe pas ou a été supprimée. |
| Séance terminée | `409` | `SEANCE_TERMINEE` | Cette séance est terminée. |
| « Suivant » pendant une question ouverte | `409` | `QUESTION_DEJA_OUVERTE` | Une question est déjà ouverte. Clôturez-la avant de passer à la suivante. |
| Clôture sans question ouverte | `409` | `AUCUNE_QUESTION_OUVERTE` | Aucune question n'est ouverte. |
| Autorisation des entrées non vérifiées sur un quiz non noté (UC15) | `409` | `QUIZ_NON_NOTE` | Ce quiz n'est pas noté : aucune connexion n'est demandée. |

**Temps réel du déroulement.** Les envois partent une fois le changement enregistré.

| Événement du dossier | Destination | Contenu |
|---|---|---|
| Ouverture, clôture, `session_terminee` | `…/etat` | `{etat, position, idQuestion, echeance, prochainPassage}` ; `echeance` nulle quand la question est close ; `prochainPassage` (UC14) daté à la clôture en passage automatique, nul sinon ; `etat = CLOTUREE` à la fin |
| `question_demarree` | `…/question` | La question, forme ci-dessus |
| `question_close` | `…/correction` | `{idQuestion, position, type, bonnesPropositions, paires, reponsesAcceptees, total, repartition}` |
| `question_close` | `/user/queue/resultat` | `{idQuestion, position, points, scoreTotal, rang, nombreParticipants, evolution, repondu, bonneReponse}` ; `position` : position de la question close (1 pour la première), la même que `GET …/classement/moi` |
| `ecran_intermediaire` | `…/ecran` | `{idQuestion, position, type, rang, delaiApresClotureSec, parametres}`, envoyé à l'heure de l'écran ; `parametres` réglés par l'UC14 (`nbLignes`, `afficherPourcentages`) |

`…` désigne `/topic/sessions/{codeAcces}`. Correction : `paires` = `[{gauche, droite, libelleGauche,
libelleDroite}]`, où `gauche` et `droite` sont les `id` des éléments envoyés avec la question (une association par
paire, dans l'ordre de la colonne de gauche) ; `reponsesAcceptees` = motifs simples seulement ; `repartition` =
`[{idProposition, nombre}]`. Une question se ferme **seule** à son échéance (horloge du serveur, 250 ms de marge) ;
avec le passage automatique (UC14), la suivante s'ouvre `delaiPassageAutoSec` après la clôture (au moins 3 s après le
dernier écran ; sans délai réglé, 5 s après le dernier écran).

### 3.5 Séances, côté étudiant (`seance`) : UC8, UC9, UC12, UC15

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `GET` | `/api/public/sessions/{codeAcces}` | Public | M | **Fait (§2).** Titre du cours et du quiz, mode noté, état ; `404` code inconnu ; `409` séance close |
| `POST` | `/api/public/sessions/{codeAcces}/participants` | Public | M | **Fait (§2).** Rejoindre sans compte `{pseudonyme}` → `201` `{idParticipant, jeton, pseudonyme}` ; `409` séance close, quiz noté ou pseudonyme pris (avec `suggestion`) ; `400` / `422` pseudonyme invalide ; `429` trop d'entrées depuis cet appareil |
| `POST` | `/api/public/sessions/{codeAcces}/participants/ldap` | Public | S | **Fait (UC15).** Entrer dans un quiz noté avec son compte de l'IUT `{identifiant, motDePasse, pseudonyme?}` → `201` `{idParticipant, jeton, pseudonyme}` (voir « Entrer dans un quiz noté » ci-dessous) |
| `POST` | `/api/public/sessions/{codeAcces}/participants/non-verifie` | Public | S | **Fait (UC15).** Formulaire de secours quand l'annuaire ne répond pas `{identifiant, nom, prenom?, pseudonyme?}` → même `201` |
| `POST` | `/api/public/sessions/{codeAcces}/reconnexion` | Étu. | M | Reprendre après une coupure → état courant + score |
| `GET` | `/api/public/sessions/{codeAcces}/etat` | Étu. | M | **Fait (UC9).** Question ouverte **sans réponses attendues**, déjà répondu, score (voir ci-dessous) ; `401` `JETON_INVALIDE` |
| `GET` | `/api/public/sessions/{codeAcces}/questions/{idQuestion}/image` | Public | M | **Fait (ticket 146).** Image de la question ouverte, pour les téléphones et l'écran projeté (voir ci-dessous) ; `404` `IMAGE_INTROUVABLE` |
| `GET` | `…/questions/{idQuestion}/propositions/{idProposition}/image`, `…/elements-gauche/{id}/image`, `…/elements-droite/{id}/image` | Public | M | **Fait (tickets 145 et 146).** Images des réponses de la question ouverte, mêmes règles (voir ci-dessous) |
| `POST` | `/api/public/sessions/{codeAcces}/reponses` | Étu. | M | **Fait (UC9).** Répondre (voir ci-dessous) → `201` `{idQuestion, horodatageServeur}`, sans points ni justesse ; erreurs ci-dessous |
| `GET` | `/api/public/sessions/{codeAcces}/classement/moi` | Étu. | M | **Fait (UC12).** Rang de l'étudiant à la dernière question close, pour E9 (voir « Rang de l'étudiant » ci-dessous) |

**Entrer dans un quiz noté (UC15).** Les deux routes répondent comme l'entrée sans compte : `201`, jeton remis une seule
fois, `Cache-Control: no-store`. Le front affiche le pseudonyme de la réponse, pas celui qui a été saisi.

- `identifiant` : 1 à 64 lettres sans accent, chiffres, `.`, `-`, `_` ; espaces autour et majuscules sans importance
  *(format à confirmer avec M. Groff)*. `motDePasse` : 1 à 128 caractères, pris tel quel. `nom` : 1 à 100 caractères ;
  `prenom` : 100 au plus ; sans caractère de contrôle.
- `pseudonyme` : mêmes règles que l'UC8. Absent ou vide, le serveur donne « Joueur1 », « Joueur2 »… Le nom et
  l'identifiant ne sont jamais renvoyés ni montrés à la salle.
- **Reprise** : le même compte retrouve son participant, son pseudonyme (celui envoyé est ignoré), ses réponses et ses
  points, avec un nouveau jeton. L'ancien appareil reçoit `401` `JETON_INVALIDE` à sa requête suivante.
- **Secours** : accepté seulement si l'enseignant l'a autorisé et si l'annuaire ne répond toujours pas. Le participant est
  signalé (`identite_verifiee` faux) et le reste même s'il se connecte ensuite avec son mot de passe.
- **Tentatives** : 5 échecs de suite bloquent l'identifiant dans la séance pendant 1 minute après le dernier *(à valider)*.
  Un annuaire qui ne répond pas ne compte pas comme un échec.

| Cas (UC15) | Statut | `code` | `error` |
|---|---|---|---|
| Corps illisible, champ obligatoire absent, champ trop long ou pseudonyme mal formé | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. (détail dans `champs`) |
| Identifiant inconnu, mot de passe faux ou compte sans rôle étudiant, sans distinction | `401` | `IDENTIFIANTS_REFUSES` | Connexion refusée : vérifie ton identifiant et ton mot de passe étudiant. |
| Code d'accès inconnu | `404` | — | Ce quiz n'existe pas : vérifie le lien ou scanne à nouveau le QR code. |
| Séance close, avant ou pendant la connexion | `409` | — | Ce quiz est terminé. |
| Quiz non noté | `409` | `QUIZ_NON_NOTE` | Ce quiz n'est pas noté : entre avec un pseudonyme. |
| Annuaire injoignable, entrée non vérifiée non autorisée | `409` | `ANNUAIRE_INDISPONIBLE` | L'annuaire de l'IUT ne répond pas. Préviens ton enseignant. |
| Annuaire injoignable, entrée non vérifiée autorisée : afficher le formulaire de secours | `409` | `ENTREE_NON_VERIFIEE` | L'annuaire de l'IUT ne répond pas. Entre avec ton nom et ton identifiant. |
| Secours non autorisé, ou annuaire de nouveau disponible : revenir à la connexion | `409` | — | Ce quiz est noté : connecte-toi avec ton compte IUT. |
| Secours avec un identifiant déjà présent dans la séance | `409` | `DEJA_PRESENT` | Cet identifiant participe déjà au quiz. Préviens ton enseignant. |
| Pseudonyme déjà pris | `409` | — | Ce pseudonyme est déjà pris. Essaie celui qui t'est proposé. (champ `suggestion`) |
| Identifiant mal formé | `422` | `IDENTITE_INVALIDE` | Vérifie ton identifiant. |
| Nom ou prénom refusé (caractère de contrôle) | `422` | `IDENTITE_INVALIDE` | Vérifie ton nom et ton prénom. |
| Pseudonyme refusé après nettoyage | `422` | — | Message de l'UC8 |
| Identifiant bloqué après 5 échecs, même avec le bon mot de passe | `429` | `TROP_DE_TENTATIVES` | Trop d'essais : attends une minute avant de réessayer. |
| Quatrième compte entré depuis le même appareil dans la séance (§2, « Limite par appareil ») | `429` | `TROP_D_ENTREES` | Trop d'entrées dans ce quiz depuis cet appareil. Préviens ton enseignant. |

Les deux routes de l'UC9 lisent le participant dans l'en-tête `X-Jeton-Participant` et répondent avec
`Cache-Control: no-store`.

**Image de la question (ticket 146).** Quand la question a une image, `question` (dans `GET …/etat`, dans le message
`…/question` et dans la réponse de l'enseignant) contient `"image": { "largeur": 1200, "hauteur": 800 }` (champ absent
sans image). Le front réserve la place avec ces dimensions et charge le fichier sur
`GET /api/public/sessions/{codeAcces}/questions/{idQuestion}/image` : fichier avec son type réel (PNG, JPEG ou WebP),
`X-Content-Type-Options: nosniff`, `Cache-Control: private, max-age=600`. La route n'a **pas** besoin du jeton de
participant, car une balise `<img>` ne peut pas envoyer d'en-tête et l'écran projeté n'a pas de jeton : le code
d'accès, qui donne déjà accès à la séance, suffit. L'image n'est servie que pour la question de la position courante
d'une séance en cours ; celle d'une question à venir, d'une séance préparée ou close donne `404` `IMAGE_INTROUVABLE`
(même réponse si la question n'a pas d'image), et `404` si le code d'accès est inconnu.

Les propositions d'un QCM peuvent aussi avoir une image (ticket 145) : `propositions[i].image` (`{largeur, hauteur}`,
absent sans image) et `libelle` vide pour une image seule. Le fichier se lit sur
`GET /api/public/sessions/{codeAcces}/questions/{idQuestion}/propositions/{idProposition}/image`, avec les mêmes
règles, les mêmes en-têtes et les mêmes `404` (proposition d'une autre question ou sans image comprises).

De même pour les éléments à relier : `elementsGauche[i].image` et `elementsDroite[i].image` (`{largeur, hauteur}`,
absent sans image, `libelle` vide pour une image seule). Les fichiers se lisent sur
`GET /api/public/sessions/{codeAcces}/questions/{idQuestion}/elements-gauche/{id}/image` et
`…/elements-droite/{id}/image`, avec l'`id` de l'élément dans la question, et les mêmes règles et les mêmes `404`.

**Répondre.** Corps selon le type de la question (un seul des trois contenus est lu) :

```json
{ "idQuestion": 12, "idPropositions": [41, 43] }
{ "idQuestion": 13, "liens": [ { "gauche": 2, "droite": 3 } ] }
{ "idQuestion": 14, "texteLibre": "protocole LDAP" }
```

- `liens` : `gauche` et `droite` sont les `id` des éléments tels que la question les a envoyés (`elementsGauche`,
  `elementsDroite`), c'est-à-dire leur place dans chaque colonne. Le serveur retrouve les paires ; un `id` inconnu
  donne `422`. Chaque élément est relié au plus une fois ; une réponse partielle est acceptée (points partiels si le
  barème le permet).
- QCM : plusieurs propositions seulement si `choixMultiple` est vrai.
- Texte libre : non vide, 1000 caractères au plus.

Le temps de réponse est **mesuré par le serveur** ; aucun horodatage envoyé par le client n'est pris en compte.

| Cas (UC9) | Statut | `code` | `error` |
|---|---|---|---|
| Jeton absent, inconnu, remplacé ou d'une autre séance | `401` | `JETON_INVALIDE` | Ta session a expiré, rejoins le quiz à nouveau. |
| Séance pas encore démarrée (première question pas ouverte) | `409` | `SEANCE_NON_DEMARREE` | Le quiz n'a pas encore commencé : attends la première question. |
| Séance terminée | `409` | `QUESTION_CLOSE` | Cette session est terminée. |
| Séance en cours, question visée qui n'est pas celle de la position courante | `409` | `QUESTION_CLOSE` | Cette question n'attend plus de réponse. |
| Réponse après l'échéance (horloge du serveur), que la question soit encore ouverte ou déjà close | `409` | `HORS_DELAI` | Temps écoulé : réponse non prise en compte. |
| Réponse déjà enregistrée | `409` | `DEJA_REPONDU` | Tu as déjà répondu. |
| Aucune proposition cochée (`champs.idPropositions`) | `422` | `REPONSE_INVALIDE` | Choisis au moins une réponse. |
| Proposition d'une autre question, ou cochée deux fois (`champs.idPropositions`) | `422` | `REPONSE_INVALIDE` | Une des réponses choisies n'existe pas pour cette question. |
| Plusieurs propositions alors que `choixMultiple` est faux (`champs.idPropositions`) | `422` | `REPONSE_INVALIDE` | Une seule réponse est possible pour cette question. |
| Aucun lien (`champs.liens`) | `422` | `REPONSE_INVALIDE` | Relie au moins un élément. |
| Élément d'une autre question, ou relié deux fois (`champs.liens`) | `422` | `REPONSE_INVALIDE` | Chaque élément de cette question se relie une seule fois. |
| Texte libre absent ou vide (`champs.texteLibre`) | `422` | `REPONSE_INVALIDE` | Ta réponse est vide. |
| Texte libre de plus de 1 000 caractères (`champs.texteLibre`) | `422` | `REPONSE_INVALIDE` | Ta réponse dépasse 1000 caractères. |
| Contenu qui ne correspond pas au type de la question (sans champ) | `422` | `REPONSE_INVALIDE` | Réponse incomplète, vérifie ta saisie. |
| `idQuestion` absent | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. (`champs.idQuestion`) |
| Corps illisible | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Erreur de base de données (rien n'est enregistré) | `500` | — | Message générique |

**État.** Lu au chargement de E8 et après chaque reconnexion :

```json
{
  "question": {
    "idQuestion": 12, "position": 1, "type": "QCM", "enonce": "…", "dureeSec": 20,
    "echeance": "2026-11-24T15:05:20+01:00",
    "propositions": [ { "idProposition": 41, "libelle": "LDAP" } ], "choixMultiple": false
  },
  "dejaRepondu": false,
  "scoreTotal": 1250,
  "rang": 3,
  "nombreParticipants": 28
}
```

- `question` vaut `null` s'il n'y a pas de question ouverte.
- `scoreTotal` et `rang` sont ceux de la **dernière question close**, pour être affichés en permanence (QUIZZARD-84) :
  les points d'une question encore ouverte n'y entrent pas, sinon le score qui monte juste après la réponse dirait si
  elle est juste. Ils sont à jour dès la clôture, comme `/user/queue/resultat`. `rang` est absent avant la première
  clôture ; même rang que le résultat envoyé à la clôture (score ; rang partagé entre ex aequo, rang suivant sauté :
  1, 2, 2, 4).
- `POINTS_A_RELIER` : `elementsGauche` et `elementsDroite` (`[{id, libelle}]`), mélangés séparément avec une graine
  secrète propre à la question dans la séance (`seance_question.graine_melange`), dans le même ordre pour tous, sur
  l'écran projeté et à chaque lecture. `id` est la place de l'élément dans sa colonne (1, 2…) : il ne dit rien de la
  paire, qui ne sort du serveur qu'avec la correction. `REPONSE_LIBRE` : ni propositions ni
  éléments.
- **Question ouverte** (hypothèse à confirmer avec l'UC7) : la page de quiz de rang `position_courante` (1 pour la
  première) de la version projetée, pages triées par page du PDF puis par ordre ; ouverte si la séance est
  `EN_COURS` et qu'`echeance_question` est fixée.

**Rang de l'étudiant (UC12).** `GET /api/public/sessions/{codeAcces}/classement/moi`, en-tête
`X-Jeton-Participant`, sans corps. Lu au chargement de E9 et **après chaque reconnexion STOMP** : le broker ne rejoue
pas les messages manqués. Réponse `200`, `Cache-Control: no-store`, la seule ligne de l'étudiant (jamais le
pseudonyme ni le score des autres) :

```json
{ "position": 2, "rang": 1, "nombreParticipants": 3, "evolution": 1, "points": 800, "scoreTotal": 1300 }
```

- Même calcul que le classement projeté (§3.6) et que le message `/user/queue/resultat` de la question : à la
  **dernière question close** (`position`, 0 avant la première clôture) ; les points d'une réponse à la question
  encore ouverte ne comptent pas.
- `rang` vaut `null` avant la clôture de la première question (« Ton rang s'affichera après la première question. »).
- `points` : points de la dernière question close ; `evolution` : places gagnées (positif) ou perdues (négatif)
  depuis la question close précédente, 0 à la première.

| Cas (UC12) | Statut | `code` | `error` |
|---|---|---|---|
| Jeton absent, inconnu, remplacé ou d'une autre séance | `401` | `JETON_INVALIDE` | Ta session a expiré, rejoins le quiz à nouveau. |
| Séance close (le front garde le dernier rang reçu et affiche « Le quiz est terminé. ») | `401` | `JETON_INVALIDE` | Ta session a expiré, rejoins le quiz à nouveau. |
| Code d'accès inconnu (ou de plus de 32 caractères) | `404` | `SESSION_INTROUVABLE` | Ce quiz n'existe pas ou est terminé. |
| Erreur de base de données | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « Rang indisponible, réessaie. » |

### 3.6 Classements (`classement`) : UC10, UC11, UC12

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `GET` | `/api/classements` | Ens. | M | **Fait (UC10).** Mes classements : nom, nombre de quiz, nombre de cours (voir ci-dessous) |
| `GET` | `/api/classements/quiz` | Ens. | M | **Fait (UC10).** Quiz à cocher dans E4, groupés par cours, avec leur nombre de participants |
| `POST` | `/api/classements` | Ens. | M | **Fait (UC10).** Créer `{nom, idQuiz: []}` → `201` détail du classement |
| `GET` | `/api/classements/{idClassement}` | Ens. | M | **Fait (UC10).** Détail : quiz reliés et lignes (pseudonymes et scores) |
| `PUT` | `/api/classements/{idClassement}` | Ens. | S | **Fait (UC10).** Renommer, relier ou délier des quiz `{nom, idQuiz: []}` → `200` détail recalculé |
| `DELETE` | `/api/classements/{idClassement}` | Ens. | S | **Fait (UC10).** Supprimer, pages de classement comprises → `204` |
| `GET` | `/api/sessions/{idSession}/classement` | Ens. | M | **Fait (UC11, UC12).** Classement projeté de la séance (E6), avec l'évolution des rangs (voir ci-dessous) |

**Fait (UC10) : créer un classement et le relier à des quiz** (écran E4). Enseignant connecté, propriétaire du
classement et des quiz, lu dans la session ; jeton CSRF pour `POST`, `PUT` et `DELETE`. Un classement d'un autre
enseignant répond comme s'il n'existait pas.

`GET /api/classements` → `200`, tableau trié par nom (vide s'il n'y en a aucun), lu aussi par le dialogue
d'insertion d'une page de classement (UC11) :

```json
[ { "idClassement": 6000, "nom": "Semestre 5", "nombreQuiz": 2, "nombreCours": 2 } ]
```

`GET /api/classements/quiz` → `200`, les cases à cocher d'E4 : **tous** les quiz de l'enseignant groupés par cours
(cours puis quiz triés par titre). `archive` signale un cours ou un quiz archivé, toujours reliable (son historique
compte) ; le front choisit de le montrer ou non. `nombreParticipants` compte les personnes distinctes des séances
closes du quiz.

```json
[ { "idCours": 6000, "titre": "Programmation avancée", "archive": false,
    "quiz": [ { "idQuiz": 6000, "titre": "Quiz 1 · QCM", "archive": false, "nombreParticipants": 32 } ] } ]
```

`POST /api/classements` et `PUT /api/classements/{idClassement}`, même corps. `PUT` remplace le nom et **toute** la
liste des quiz reliés (bouton « Enregistrer » d'E4) : un quiz absent de la liste est délié.

```json
{ "nom": "Semestre 5", "idQuiz": [6000, 6002] }
```

`201` (`Location: /api/classements/{id}`) ou `200`, `Cache-Control: no-store`, avec le détail (même forme que
`GET /api/classements/{idClassement}`) :

```json
{ "idClassement": 6000, "nom": "Semestre 5", "cumule": true, "nombreQuiz": 2, "nombreCours": 2,
  "nombreParticipants": 4,
  "quiz": [ { "idQuiz": 6000, "titre": "Quiz 1 · QCM", "archive": false, "idCours": 6000,
              "titreCours": "Programmation avancée", "nombreSeances": 2 } ],
  "lignes": [ { "rang": 1, "pseudonyme": "Lili", "scoreTotal": 1500, "nombreSeances": 2 } ] }
```

- `nom` : 1 à 150 caractères après retrait des espaces autour, unique pour l'enseignant, majuscules et minuscules
  confondues. `idQuiz` : au moins un quiz (le « classement vide » d'E4 n'existe que côté front), 200 au plus ; les
  doublons sont ignorés.
- `cumule` vaut `true` dès que le classement relie plusieurs quiz.
- Lignes **calculées à la lecture**, jamais stockées : délier un quiz ou corriger une réponse libre (UC16) les
  recalcule. Toutes les séances **closes** de chaque quiz relié comptent ; une séance préparée ou en cours, non.
  Une même personne est reconnue par son identifiant LDAP en quiz noté, par son pseudonyme (majuscules et espaces
  autour ignorés) en quiz non noté ; le pseudonyme affiché est celui de sa séance la plus récente. Ordre : comme le
  classement de séance (DESIGN.md §7) : score décroissant ; les ex aequo partagent le même `rang` et le rang suivant
  est sauté (1, 2, 2, 4), ils sont listés dans l'ordre alphabétique de leur pseudonyme ; ni le temps de réponse ni
  l'ordre d'arrivée ne comptent.
- Pseudonymes et scores seulement, jamais une identité. `lignes` vide sans séance close (pas une erreur).

`DELETE /api/classements/{idClassement}` → `204`. Les pages de ce classement insérées dans les cours (UC11) sont
retirées dans la même transaction, les rangs des pages restées au même endroit sont resserrés et les cours touchés
sont datés. Les quiz, les séances et leurs scores ne sont pas touchés. Action sensible journalisée
(`classement_supprime`).

| Cas (UC10) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Jeton CSRF absent (`POST`, `PUT`, `DELETE`) | `403` | — | Action non autorisée. |
| JSON illisible, identifiant du mauvais type dans le corps | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Identifiant de classement mal formé dans le chemin | `400` | — | La requête est mal formée. |
| Identifiant de quiz `null`, plus de 200 quiz (`champs.idQuiz…`) | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Nom absent, vide ou de plus de 150 caractères (`champs.nom`) | `422` | `NOM_CLASSEMENT_INVALIDE` | Le nom est obligatoire (150 caractères au plus). |
| Aucun quiz relié (`champs.idQuiz`) | `422` | `CLASSEMENT_SANS_QUIZ` | Cochez au moins un quiz. |
| Quiz inexistant ou d'un autre enseignant (rien n'est enregistré) | `404` | `QUIZ_INTROUVABLE` | Quiz introuvable : seuls vos quiz peuvent être reliés. |
| Classement inexistant ou d'un autre enseignant | `404` | `CLASSEMENT_INTROUVABLE` | Classement introuvable. |
| Nom déjà utilisé par un autre de ses classements | `409` | `NOM_CLASSEMENT_DEJA_UTILISE` | Vous avez déjà un classement de ce nom. |

**Classement projeté d'une séance (E6).** `GET /api/sessions/{idSession}/classement`, lu à l'ouverture de E6 et
pour relire le classement si la connexion temps réel est perdue. Enseignant propriétaire de la séance. Les dossiers
de l'UC11 (5.1.14) et de l'UC12 (5.1.9) nommaient les champs différemment : la réponse réunit les deux, avec les noms
de l'UC12 et du reste de l'API (`nombreParticipants`, `scoreTotal`). C'est aussi le corps prévu pour
`/topic/sessions/{codeAcces}/classement` (§4), diffusé après chaque clôture de question (UC12).

```json
{ "titre": "Quiz réseaux", "position": 2, "cumule": false, "nombreParticipants": 32,
  "lignes": [ { "rang": 1, "pseudonyme": "Alice", "scoreTotal": 3820, "evolution": 0 },
              { "rang": 2, "pseudonyme": "Bob", "scoreTotal": 3610, "evolution": 3 } ] }
```

- Calculé à la lecture, jamais stocké, à la **dernière question close** (`position`, 0 avant la première clôture) :
  pendant une question ouverte, ses points ne comptent pas encore (même règle que `GET .../etat` de l'étudiant).
- Ordre : score décroissant ; les ex aequo partagent le même rang et le rang suivant est sauté (1, 2, 2, 4) ; les ex
  aequo sont listés dans l'ordre alphabétique de leur pseudonyme (DESIGN.md §7). `evolution` : places gagnées (positif) ou perdues (négatif) depuis la question close précédente,
  0 à la première.
- `titre` : titre du quiz de la séance. `cumule` vaut toujours `false` : le classement cumulé de plusieurs quiz
  viendra avec l'UC10 (la route ne dit pas quel classement cumuler).
- `lignes` vide tant qu'aucune question n'est close (pas une erreur). Pseudonymes et scores seulement, jamais une
  identité. `Cache-Control: no-store`.
- `401` pas connecté ; `403` « Action non autorisée. » (séance d'un autre enseignant) ; `404` `SEANCE_INTROUVABLE`.

### 3.7 Résultats et correction (`resultat`) : UC16, UC17, UC18

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `GET` | `/api/cours/{idCours}/sessions` | Ens. | S | **Fait (UC17).** Séances terminées du cours : date, quiz, mode noté, nombre de participants |
| `GET` | `/api/sessions/{idSession}/resultats` | Ens. | S | **Fait (UC17).** Résultats par question et par participant, synthèse (E10) |
| `GET` | `/api/sessions/{idSession}/questions/{idQuestion}/reponses-libres` | Ens. | S | **Fait (UC16).** Énoncé, motifs et groupes de réponses identiques avec leur statut (E11) |
| `POST` | `/api/sessions/{idSession}/questions/{idQuestion}/motifs/test` | Ens. | S | **Fait (UC16).** Tester un motif sur les groupes à examiner, sans écriture |
| `PUT` | `/api/sessions/{idSession}/questions/{idQuestion}/corrections` | Ens. | S | **Fait (UC16).** « Enregistrer et recalculer » : décisions, points finaux, scores |
| `GET` | `/api/sessions/{idSession}/export.csv` | Ens. | S | **Fait (UC18).** Fichier CSV des résultats (`text/csv`), journalisé (E10, « Exporter en CSV ») |

La route « ajouter un motif et l'appliquer » et la route `POST /api/sessions/{idSession}/recalcul` prévues au départ
sont remplacées par le test d'un motif et par le recalcul fait dans la même requête que les décisions (dossier de
conception, UC16).

**Fait (UC17) : consulter les résultats d'une séance** (écran E10, ouvert par le bouton « Résultats » d'un cours sur
E2). Enseignant connecté, propriétaire du cours ; deux lectures seules (rien n'est écrit, rien n'est journalisé),
`Cache-Control: no-store` (pseudonymes, identités). Pas de cache côté serveur : un score peut changer après une
correction (UC16). Les dates portent le décalage horaire du serveur.

| Cas (UC17) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Identifiant de cours ou de séance mal formé | `400` | — | La requête est mal formée. |
| Cours inexistant ou d'un autre enseignant (liste des séances) | `404` | `COURS_INTROUVABLE` | Cours introuvable. |
| Séance inexistante ou supprimée (purge) | `404` | `SEANCE_INTROUVABLE` | Cette séance n'existe pas ou a été supprimée. |
| Séance d'un autre enseignant | `403` | — | Action non autorisée. |
| Séance pas encore clôturée | `409` | `SEANCE_NON_TERMINEE` | Cette séance n'est pas encore terminée. |
| Base en panne | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « Les résultats n'ont pas pu être chargés, réessayez. » |

`GET /api/cours/{idCours}/sessions` → `200`, les séances **terminées** (`CLOTUREE`) des quiz du cours, de la plus
récente à la plus ancienne, même si le cours ou le quiz est archivé ; tableau vide s'il n'y en a aucune. `estNote` est
le mode de la séance, figé au lancement. Les filtres (date, noté, étudiant) sont appliqués par le front.

```json
[{ "idSession": 31, "dateCloture": "2026-10-06T10:15:00+02:00", "idQuiz": 7, "titreQuiz": "Quiz 1",
   "estNote": true, "nbParticipants": 32 }]
```

`GET /api/sessions/{idSession}/resultats` → `200` :

```json
{ "idSession": 31, "titreQuiz": "Quiz 1", "dateCloture": "2026-10-06T10:15:00+02:00", "estNote": true,
  "nbQuestions": 3, "nbParticipants": 32, "nbReponsesAExaminer": 12,
  "synthese": { "reussiteMoyenne": 0.53, "scoreMoyen": 3214, "tempsMoyenMs": 31000 },
  "questions": [
    { "idQuestion": 12, "position": 1, "enonce": "Quel port pour HTTP ?", "type": "QCM", "tauxReussite": 0.66,
      "tempsMoyenMs": 14000, "repartition": [{ "cle": "A", "libelle": "80", "nombre": 21 },
        { "cle": "B", "libelle": "", "nombre": 3,
          "image": { "idImage": 32, "url": "/api/images/32", "largeur": 600, "hauteur": 400 } }] }
  ],
  "participants": [
    { "rang": 1, "idParticipant": 304, "pseudonyme": "Capybara", "identite": "Camille Roux (croux)",
      "identiteVerifiee": true, "points": [{ "idQuestion": 12, "points": 1000 }], "total": 4820 }
  ] }
```

- `questions` : celles jouées dans la séance (copie figée `seance_question`), dans l'ordre figé au lancement
  (`seance_question.position`) : modifier ensuite une question jouée ne change pas sa place. `tauxReussite` (0 à 1) est la part des participants de la séance qui ont obtenu des points à la question
  (ceux qui n'ont pas répondu comptent pour 0) ; distinct du taux par réponse de DESIGN.md §3.3. `tempsMoyenMs` est la
  moyenne des temps mesurés par le serveur, `null` sans réponse.
- `repartition` selon le type : une entrée par proposition d'un QCM (`cle` = `A`, `B`… dans l'ordre d'affichage,
  sans la justesse ; `image` présente quand la proposition en a une, ticket 145, lue sur `url` ; `libelle` vide pour
  une image seule) ; `ACCEPTEES` (par motif ou validées), `A_EXAMINER`, `REFUSEES` pour une réponse libre ;
  `TOUTES`, `PARTIEL`, `AUCUNE` (liens justes) pour des points à relier.
- `participants`, du premier au dernier : score total décroissant ; les ex aequo partagent le même `rang` et le rang
  suivant est sauté (1, 2, 2, 4) ; ils sont listés dans l'ordre alphabétique de leur pseudonyme (règle du classement
  de séance). `points` donne chaque question dans l'ordre de `questions` ;
  `points` vaut 0 quand le participant n'a pas répondu, comme pour une réponse fausse. `identite` (« Prénom Nom
  (identifiant) ») n'est présente que pour un quiz noté et une identité connue ; `identiteVerifiee` vaut `false` pour
  une entrée « identité non vérifiée ».
- `synthese` : moyennes simples (taux de réussite des questions, scores totaux, temps de toutes les réponses) ;
  `null` quand il n'y a rien à moyenner, le front masque alors la carte.
- `nbReponsesAExaminer` : réponses libres pas encore corrigées ; un quiz noté ne doit pas servir à l'évaluation tant
  qu'il en reste.

**Fait (UC18) : exporter les résultats en CSV** (bouton « Exporter en CSV » de E10). Enseignant connecté, propriétaire
de la séance ; cours ou quiz archivé accepté. Pas de corps, pas de jeton CSRF. Mêmes cas d'erreur que
`GET …/resultats` (400, 401, 403, 404 `SEANCE_INTROUVABLE`, 409 `SEANCE_NON_TERMINEE`, 500 `ERREUR_SERVEUR`), avec le
corps JSON commun et jamais de fichier ; pour un 500, le front affiche « L'export a échoué, réessayez. ».

`GET /api/sessions/{idSession}/export.csv` → `200`, `Content-Type: text/csv;charset=UTF-8`, `Cache-Control: no-store`,
`Content-Disposition: attachment; filename="resultats-quiz-1-2026-10-06.csv"` :

```text
Rang;Nom;Prénom;Identifiant;Identité vérifiée;Pseudo;Q1 - Quel port pour HTTP ?;Q2 - Expliquez le polymorphisme;Total
1;Martin;Camille;cmartin;oui;Capybara;1000;900;1900
2;Leroy;Sarah;sleroy;non;NullPointer;760;0;760
```

- Tous les participants de la séance, dans l'ordre de `participants` ; mêmes rangs, points et totaux que
  `GET …/resultats`. Le filtre « Étudiant… » de E10 ne s'applique pas. Sans participant : l'en-tête seul.
- Quiz non noté : colonnes `Rang;Pseudo;Q1 - …;Total`, sans aucune identité.
- Nom du fichier : `resultats-{titre du quiz}-{date de clôture}.csv`, terminé par `-provisoire` pour un quiz noté qui a
  encore des réponses à examiner. Format détaillé (encodage, guillemets, formules) : DESIGN.md §8.
- Action sensible `resultats_exportes`. Le fichier n'est envoyé qu'une fois la trace écrite.

**Fait (UC16) : corriger les réponses libres** (écran E11, ouvert depuis les résultats de la séance). Enseignant
connecté, propriétaire de la séance ; jeton CSRF pour `POST` et `PUT`. Les trois routes renvoient
`Cache-Control: no-store` (textes d'étudiants, pseudonymes) et font les mêmes contrôles, dans cet ordre :

| Cas (UC16) | Statut | `code` | `error` |
|---|---|---|---|
| Pas connecté | `401` | — | Vous devez être connecté. |
| Corps mal formé (`champs.<champ>`) : liste vide ou de plus de 300 décisions, texte vide ou de plus de 1 000 caractères, même texte deux fois (`champs.sansDoublon`) | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| JSON illisible, décision autre que `VALIDEE` ou `REFUSEE`, mode autre que `SIMPLE` ou `REGEX` | `400` | `REQUETE_INVALIDE` | Certaines valeurs sont invalides. |
| Séance inexistante ou supprimée (purge) | `404` | `SEANCE_INTROUVABLE` | Cette séance n'existe pas ou a été supprimée. |
| Séance d'un autre enseignant | `403` | — | Action non autorisée. |
| Séance pas encore clôturée | `409` | `SEANCE_NON_TERMINEE` | La correction se fait après la séance : clôturez-la d'abord. |
| Question pas jouée dans la séance (hors du quiz, ou ajoutée après le lancement) | `404` | `QUESTION_INTROUVABLE` | Question introuvable. |
| Question qui n'est pas à réponse libre | `422` | `QUESTION_NON_LIBRE` | Seules les réponses libres se corrigent. |
| Décision sur un groupe qui n'existe pas (aucune écriture) | `422` | `GROUPE_INCONNU` | Les réponses ont changé : rechargez la page. |
| Motif testé de plus de 500 caractères ou qui ne compile pas (`champs.motif`) | `422` | `MOTIF_INVALIDE` | Motif invalide : 500 caractères au plus, syntaxe correcte. |
| Base en panne (aucune décision ni aucun score modifié) | `500` | `ERREUR_SERVEUR` | Message générique ; le front affiche « La correction a échoué, réessayez. » |

`GET …/reponses-libres` → `200` ; les groupes les plus nombreux d'abord, `exemple` est un texte tel que saisi,
`decision` est absente tant que le groupe n'est pas tranché :

```json
{ "idSession": 4, "idQuestion": 12, "enonce": "Quel protocole sert à l'annuaire ?",
  "motifs": [{ "motif": "ldap", "mode": "SIMPLE" }],
  "groupes": [
    { "texteNormalise": "annuaire ldap", "exemple": "Annuaire LDAP", "nbReponses": 2, "statut": "A_EXAMINER" },
    { "texteNormalise": "ldap", "exemple": "LDAP", "nbReponses": 2, "statut": "VALIDEE", "decision": "VALIDEE" }
  ],
  "resteAExaminer": 2 }
```

`POST …/motifs/test`, corps `{ "motif": "*ldap", "mode": "SIMPLE" }` → `200 { "groupesAcceptes": ["annuaire ldap"] }`,
parmi les seuls groupes `A_EXAMINER`, avec le même moteur (RE2/J) que les motifs de la question. Le motif n'est pas
ajouté à la question.

`PUT …/corrections`, corps : 1 à 300 décisions, une par groupe, le texte tel que renvoyé par la lecture :

```json
{ "decisions": [{ "texteNormalise": "annuaire ldap", "decision": "VALIDEE" },
                { "texteNormalise": "smtp", "decision": "REFUSEE" }] }
```

`200`, l'effet sur les scores (élément « Effet sur les scores » de E11) :

```json
{ "idSession": 4, "idQuestion": 12, "nbGroupesCorriges": 2, "nbReponsesModifiees": 3, "resteAExaminer": 0,
  "participantsModifies": [{ "idParticipant": 31, "pseudonyme": "Chloé", "ancienScore": 0, "nouveauScore": 800 }] }
```

Une réponse validée reçoit les points d'une réponse juste avec le barème **figé au lancement** et son temps de
réponse ; refusée, 0. Une nouvelle décision remplace l'ancienne. Écriture tout ou rien, ligne de la séance verrouillée ;
action sensible `reponses_libres_corrigees` (sans texte ni pseudonyme).

### 3.8 Administration (`administration`)

| Méthode | Route | Accès | Prio | Description |
|---|---|---|---|---|
| `DELETE` | `/api/admin/sessions/{idSession}` | Admin | S | Supprimer une séance et ses données (droit à l'oubli) |
| `DELETE` | `/api/admin/participants/{idParticipant}` | Admin | S | Supprimer les données d'un participant |
| `GET` | `/api/admin/stockage` | Admin | S | **Fait (UC19).** Occupation du disque, part de l'historique et des orphelins, alerte ; journalise la consultation |
| `GET` | `/api/admin/contenus` | Admin | S | **Fait (UC19).** Cours et quiz de tous les enseignants, avec leur taille et leurs séances clôturées |
| `GET` | `/api/admin/fichiers/orphelins` | Admin | S | **Fait (UC19).** Fichiers et images qui ne servent plus à aucun cours ni quiz |
| `GET` | `/api/admin/journal` | Admin | S | **Fait (UC19).** 50 dernières actions d'administration |
| `DELETE` | `/api/admin/versions/{idVersion}/fichier` | Admin | C | Supprimer le fichier d'une version (la ligne reste) |

La purge à échéance (3 mois, 12 mois, 6 mois) est une tâche planifiée, sans route.

**Fait (UC19) : suivre l'espace de stockage** (écran E12). Une route par bloc de l'écran, sans paramètre : si l'une
échoue, les autres s'affichent. Tailles en octets, dates avec le décalage horaire du serveur. Aucune réponse, aucun
score, aucune identité d'étudiant ; d'un contenu, l'administrateur voit le titre et le nom de l'enseignant.

`GET /api/admin/stockage`

```json
{ "totalOctets": 536870912000, "utiliseOctets": 323196289024, "historiqueSeancesOctets": 12884901888,
  "orphelinsOctets": 437256192, "seuilAlertePourcent": 80, "alerte": false }
```

- Espace du disque qui porte `STOCKAGE_DOSSIER`. `alerte` vaut `true` dès que l'espace utilisé atteint le seuil
  (`STOCKAGE_SEUIL_ALERTE`, 80 % par défaut).
- `historiqueSeancesOctets` : tables des séances et des réponses en base. Si PostgreSQL est sur un autre disque que les
  fichiers, cette part n'est pas incluse dans `utiliseOctets` *(à vérifier sur le serveur de l'IUT)*.
- Seule route qui écrit `stockage_consulte` dans le journal : à appeler à l'ouverture de E12, pas après une suppression.

`GET /api/admin/contenus`

```json
[ { "type": "COURS", "id": 12, "titre": "CM 2 Réseaux", "numeroVersion": 4, "enseignant": "J. Martin",
    "taille": 1932735283, "nombreSeances": 6, "dateDerniereSeance": "2026-09-12T10:15:00+02:00", "archive": false },
  { "type": "QUIZ", "id": 31, "titre": "Quiz révision S3", "numeroVersion": null, "enseignant": "J. Martin",
    "taille": 220200960, "nombreSeances": 2, "dateDerniereSeance": "2026-06-19T09:00:00+02:00", "archive": true } ]
```

- Du plus volumineux au plus léger ; à taille égale, par titre. Contenus archivés compris.
- `taille` d'un quiz : ses images encore présentes (questions, même archivées, propositions, éléments à relier). D'un
  cours : les PDF encore présents de toutes ses versions et les images de ses quiz *(proposé)*. Un quiz compte donc dans
  sa ligne et dans celle de son cours : ne pas additionner les lignes.
- `nombreSeances` et `dateDerniereSeance` (`null` sans séance) : séances clôturées seulement.

`GET /api/admin/fichiers/orphelins`

```json
[ { "idFichier": "f-dGVtcG9yYWlyZS9pbXBvcnQtNDgyOTEzLnBkZg", "nom": "import-482913.pdf", "taille": 432013312,
    "date": "2026-09-14T08:30:00+02:00" } ]
```

- Fichier du stockage qu'aucune ligne `version_cours` ou `image` ne désigne (import interrompu compris), ou image sans
  question qu'aucune proposition ni paire n'utilise. Jamais avant **24 h** *(proposé)* : une image envoyée dans
  l'éditeur reste sans question jusqu'à l'enregistrement.
- `idFichier` est opaque : `f-` et le chemin relatif en Base64url, ou `i-` et l'identifiant de l'image. `nom` est le nom
  sur le disque, tiré au hasard, jamais celui donné par l'enseignant. Du plus volumineux au plus léger.

`GET /api/admin/journal`

```json
[ { "date": "2026-10-09T14:02:00+02:00", "action": "SUPPRESSION_FICHIERS", "nom": "Quiz révision S3",
    "espaceLibere": 220200960, "nombreSeances": null },
  { "date": "2026-09-25T17:15:00+02:00", "action": "CONSULTATION", "nom": null, "espaceLibere": null,
    "nombreSeances": null } ]
```

- `action` : `CONSULTATION` (`stockage_consulte`), `ARCHIVAGE` (`contenu_archive`), `SUPPRESSION` (`contenu_supprime`,
  `orphelin_supprime`) ou `SUPPRESSION_FICHIERS` (`fichiers_supprimes`). Seule la première est écrite aujourd'hui, les
  autres viendront avec l'UC20, avec `cible`, `type` (`COURS` ou `QUIZ`), `nombreSeances` et `espaceLibere`.
- `nom` : titre relu dans `cours` ou `quiz` ; « Cours n° 12 » ou « Quiz n° 31 » si le contenu a été supprimé ; `cible`
  telle quelle pour un fichier orphelin.

Erreurs des quatre routes : `401` « Vous devez être connecté. » ; `403` « Action non autorisée. » (compte enseignant) ;
`500` `ERREUR_SERVEUR` (base en panne, ou dossier de stockage illisible pour `stockage` et `fichiers/orphelins`).

## 4. Temps réel (WebSocket / STOMP)

- Point d'entrée : `/ws` (WebSocket, STOMP). Préfixe des destinations applicatives : `/app` ; abonnements :
  `/topic` (diffusion) et `/user/queue` (message personnel).
- Le serveur **pousse** ; les commandes passent par l'API REST (§3.4, §3.5).
- Authentification : cookie de session pour l'enseignant ; en-tête STOMP `X-Jeton-Participant` dans la trame
  `CONNECT` pour l'étudiant. Un abonnement à une séance d'un autre enseignant est refusé.
- **Fait (UC9)** : la poignée de main `/ws` est publique, le contrôle se fait dans la trame STOMP.
  - `CONNECT` avec un jeton inconnu, ou sans jeton ni session d'enseignant (un administrateur est refusé), hors mode
    développement (`SECURITE_OUVERTE`) : trame `ERROR` dont l'en-tête `message` vaut `JETON_INVALIDE`.
  - **Fait (UC1)** : l'enseignant se connecte sans jeton, avec son cookie de session envoyé à la poignée de main. Il ne
    s'abonne qu'à `/topic/sessions/{codeAcces}/…` de ses propres séances et à `/user/queue/**` ; tout autre
    abonnement reçoit une trame `ERROR` `ABONNEMENT_REFUSE`.
  - Un étudiant ne s'abonne qu'à `/topic/sessions/{sonCode}/etat`, `/question`, `/correction` et à
    `/user/queue/**` ; tout autre abonnement reçoit une trame `ERROR` `ABONNEMENT_REFUSE`.
  - Envoi d'une réponse par STOMP (dossier de conception) : `SEND /app/sessions/{idSession}/reponses`, même corps
    que la route REST plus `requestId`. Accusé `{requestId, idQuestion, horodatageServeur}` sur
    `/user/queue/reponses`, erreurs `{requestId, code, statut, error}` sur `/user/queue/erreurs` (mêmes codes que
    §3.5, `REQUETE_INVALIDE` 400 pour un message mal formé). Le front actuel répond en REST : les deux chemins
    appellent le même cas d'usage.

| Destination | Abonnés | Contenu | Quand |
|---|---|---|---|
| `/topic/sessions/{codeAcces}/etat` | Tous | `{etat, position, idQuestion, echeance, prochainPassage}` | Changement d'état, ouverture et clôture d'une question |
| `/topic/sessions/{codeAcces}/question` | Tous | Énoncé, propositions **sans** `estCorrecte`, durée, échéance | Ouverture d'une question |
| `/topic/sessions/{codeAcces}/connectes` | Enseignant | `{nombre}` | Entrée ou départ d'un participant |
| `/topic/sessions/{codeAcces}/repartition` | Enseignant | **Fait (UC9).** `{idQuestion, total, propositions: [{idProposition, nombre}]}` (`propositions` vide hors QCM) | Après chaque réponse validée (regroupé, au plus 1 envoi toutes les 300 ms) |
| `/topic/sessions/{codeAcces}/correction` | Tous | Bonnes réponses, répartition finale | Clôture de la question |
| `/topic/sessions/{codeAcces}/ecran` | Enseignant | **Fait (UC7, UC14).** `{idQuestion, position, type, rang, delaiApresClotureSec, parametres}` | Après la clôture, selon la configuration de l'UC14 |
| `/topic/sessions/{codeAcces}/classement` | Enseignant | **Fait (UC12).** Même corps que `GET /api/sessions/{idSession}/classement` (§3.6) : `{titre, position, cumule, nombreParticipants, lignes: [{rang, pseudonyme, scoreTotal, evolution}]}` ; abonnement refusé aux jetons de participant (`ABONNEMENT_REFUSE`) | Après la clôture de chaque question, séance en cours avec au moins un participant |
| `/user/queue/reponses` | Un étudiant | `{requestId, idQuestion, horodatageServeur}` | Réponse envoyée par STOMP et enregistrée |
| `/user/queue/erreurs` | Un étudiant | `{requestId, code, statut, error}` | Message STOMP refusé |
| `/user/queue/resultat` | Un étudiant | **Fait (UC7).** `{idQuestion, position, points, scoreTotal, rang, nombreParticipants, evolution, repondu, bonneReponse}` ; reprise par `GET …/classement/moi` (UC12, §3.5) | Après la clôture de chaque question |

Exemple de message `/topic/sessions/{codeAcces}/question` :

```json
{
  "idQuestion": 12,
  "position": 3,
  "type": "QCM",
  "enonce": "Quel protocole sert à l'annuaire de l'IUT ?",
  "propositions": [ { "idProposition": 41, "libelle": "LDAP" }, { "idProposition": 42, "libelle": "SMTP" } ],
  "dureeSec": 20,
  "echeance": "2026-11-12T14:05:20+01:00"
}
```

Les dates (`echeance`, `horodatageServeur`) partent avec leur décalage horaire (`+01:00`), pour que le navigateur
les lise sans ambiguïté de fuseau. Le front calcule le temps restant à partir d'`echeance` et de l'heure du serveur (en-tête `Date` d'une réponse
REST), pour ne pas dépendre de l'horloge du téléphone.

## 5. Documentation interactive

Générée depuis les contrôleurs par `springdoc-openapi` (configuration : `shared/infrastructure/config/OpenApiConfig`) :

| Élément | Adresse |
|---|---|
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Schéma OpenAPI (JSON) | `http://localhost:8080/v3/api-docs` |

- Swagger UI est servie par l'application (aucun CDN).
- **Accès** : réservé à un compte connecté (401 sinon). En développement, `SECURITE_OUVERTE=true` l'ouvre comme
  le reste de l'API.
- Le canal temps réel (`/ws`, STOMP) n'est pas décrit par OpenAPI : la référence reste le §4.

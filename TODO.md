# TODO – back-end Quizzard

Reste à faire côté back-end, classé par priorité MoSCoW du cahier des charges. Le détail des tickets vit dans Jira ;
ce fichier donne la vue d'ensemble et se met à jour à chaque Sprint Review.

## Fait

- **UC1 « S'authentifier »** (QUIZZARD-198, feature `compte`) : `GET /api/auth/csrf`, `POST /api/auth/connexion`,
  `GET /api/auth/moi`, `POST /api/auth/deconnexion` ; comptes provisoires `COMPTES_PROVISOIRES`, limite de tentatives ;
  connexion STOMP de l'enseignant, limitée à ses propres séances. Sans migration. Contrat dans
  [docs/API.md](docs/API.md) §3.1 et §4.
- **UC15 « S'authentifier à un quiz noté »** (QUIZZARD-202, feature `seance`) :
  `POST /api/public/sessions/{codeAcces}/participants/ldap` et `…/participants/non-verifie`,
  `POST /api/sessions/{idSession}/identites-non-verifiees` ; reprise du même compte, limite de tentatives. Sans migration.
  Contrat dans [docs/API.md](docs/API.md) §3.4 et §3.5. Jamais essayé sur le vrai annuaire : réglages `LDAP_…`, compte de
  lecture, certificat et règle de verrouillage des comptes à obtenir de M. Groff.
- **UC9 « Répondre à une question »** (QUIZZARD-33) : `POST /api/public/sessions/{codeAcces}/reponses`,
  `GET .../etat`, envoi STOMP `/app/sessions/{idSession}/reponses`, contrôle du jeton à la connexion STOMP,
  répartition en direct vers l'enseignant. Contrat dans [docs/API.md](docs/API.md) §3.5 et §4.
- **UC3 « Insérer une page de quiz dans le cours »** (QUIZZARD-39) : `POST /api/cours/{idCours}/pages-quiz`,
  migration V2 (position des pages différée). Contrat dans [docs/API.md](docs/API.md) §3.2.
- **UC13 « Paramétrer le barème d'une question »** : `PUT /api/questions/{idQuestion}/bareme` ; `Bareme` déplacé
  de `seance/domain` vers `quiz/domain`. Contrat dans [docs/API.md](docs/API.md) §3.3.
- **UC5 « Définir la durée du quiz »** : `GET`/`PUT /api/quiz/{idQuiz}/duree` (durée par défaut du quiz, durée
  effective de chaque question ; la durée propre d'une question reste dans le barème, UC13). En séance, l'échéance
  d'une question ouverte se calcule avec la durée figée dans `seance_question`. Sans migration. Contrat dans
  [docs/API.md](docs/API.md) §3.3.
- **Copie figée du barème** (migration V4, table `seance_question`) : remplie au lancement (UC7), lue par le calcul
  des points (UC9) et la correction (UC16) ; un barème modifié après coup ne touche plus une séance lancée ou passée.
- **UC16 « Corriger les réponses libres »** (feature `resultat`) : `GET .../questions/{idQuestion}/reponses-libres`,
  `POST .../motifs/test`, `PUT .../corrections` sous `/api/sessions/{idSession}`. Contrat dans
  [docs/API.md](docs/API.md) §3.7.
- **UC4 « Choisir le type de question »** : `GET`/`PUT /api/questions/{idQuestion}/contenu`, `POST /api/images`,
  `GET /api/images/{idImage}`, `POST /api/motifs/test` ; copie d'une question verrouillée modifiée ; sans migration.
  Contrat dans [docs/API.md](docs/API.md) §3.3.
- **Image sur les réponses** (ticket 145, migrations V5 et V6) : `idImage` par proposition de QCM, `idImageGauche` et
  `idImageDroite` par paire « points à relier » dans le `PUT`, avec leurs images dans le `GET`/`PUT` ; image de chaque
  proposition dans la répartition des résultats (UC17).
- **Éditeur E3, pages insérées** : `GET /api/cours/{idCours}/versions/{idVersion}/pages`, `DELETE` et `PATCH`
  `/api/pages/{idPage}` (retirer, déplacer), `GET .../versions/{idVersion}/fichier` (PDF pour PDF.js).
- **Éditeur E3, supprimer une question** : `DELETE /api/questions/{idQuestion}` archive la question (jamais
  d'effacement) et retire sa page de la dernière version du cours ; sans migration. Contrat dans
  [docs/API.md](docs/API.md) §3.3.
- **UC17 « Consulter les résultats d'une séance »** (feature `resultat`) : `GET /api/cours/{idCours}/sessions`
  (historique des séances terminées) et `GET /api/sessions/{idSession}/resultats` (par question, par participant,
  synthèse, `nbReponsesAExaminer`) ; lecture seule, sans migration. Contrat dans [docs/API.md](docs/API.md) §3.7.
- **UC11 « Intégrer le classement au cours »** : `POST /api/cours/{idCours}/versions/{idVersion}/pages` (page de
  classement), `idClassement` et `nomClassement` dans la lecture et le déplacement des pages ; classement projeté
  `GET /api/sessions/{idSession}/classement` (feature `classement`, contrat commun UC11/UC12). Sans migration.
  Contrat dans [docs/API.md](docs/API.md) §3.2 et §3.6.
- **UC12 « Consulter le classement »** : diffusion de `/topic/sessions/{codeAcces}/classement` après chaque
  clôture (événement `QuestionCloturee` publié par l'UC7, même corps que la route de l'UC11 ; abonnement refusé aux
  étudiants) et rang de l'étudiant `GET /api/public/sessions/{codeAcces}/classement/moi` (reprise de E9). Sans
  migration. Contrat dans [docs/API.md](docs/API.md) §3.5, §3.6 et §4. Ex aequo : même rang, puis rang
  suivant sauté (1, 2, 2, 4), affichés par ordre alphabétique (règle du client du 09/12/2026, appliquée aussi au
  message de l'UC7 et aux résultats de l'UC17). Code inconnu sur `…/classement/moi` : 404 `SESSION_INTROUVABLE` ;
  `position` ajoutée au message `/user/queue/resultat`. Reste côté front : relire `…/classement/moi` après chaque
  reconnexion STOMP.
- **UC10 « Créer un classement et le relier à des quiz »** (feature `classement`) : `GET`/`POST /api/classements`,
  `GET /api/classements/quiz` (cases à cocher d'E4), `GET`/`PUT`/`DELETE /api/classements/{idClassement}` ;
  classement simple ou cumulé calculé à la lecture sur les séances closes ; sans migration. Contrat dans
  [docs/API.md](docs/API.md) §3.6.
- **UC14 « Configurer le déroulé du quiz »** : `GET`/`PUT /api/quiz/{idQuiz}/deroule` (mode noté, passage manuel ou
  automatique, affichage du cours, écrans intermédiaires par question avec leurs paramètres) ; action sensible
  `mode_quiz_modifie` ; écrans par défaut à la création d'une question (UC3). En séance : passage automatique compté
  depuis la clôture, `prochainPassage` dans `/etat` et `GET /api/sessions/{idSession}`, `parametres` dans `…/ecran`.
  Sans migration. Contrat dans [docs/API.md](docs/API.md) §3.3 et §3.4. Reste : le contenu des écrans dans
  `…/ecran` (bonne réponse, répartition, lignes du classement) prévu par le dossier ; aujourd'hui E5 les compose avec
  `…/correction` et `…/classement`. Côté front : appeler la route depuis E3, porter les écrans par question.
- **UC18 « Exporter les résultats en CSV »** (QUIZZARD-25, feature `resultat`) :
  `GET /api/sessions/{idSession}/export.csv`, action sensible `resultats_exportes`, `Content-Disposition` exposé par
  CORS ; sans migration. Contrat dans [docs/API.md](docs/API.md) §3.7, format dans [docs/DESIGN.md](docs/DESIGN.md) §8.
  Reste : titre des colonnes de questions à valider avec le client ; côté front, activer le bouton de E10.
- **UC6 « Réutiliser les quiz d'un cours modifié »** (QUIZZARD-210) : `POST /api/cours/{idCours}/versions` (nouvelle
  version du PDF, positions proposées) et `POST .../versions/{idVersion}/pages/validation` ; `valide`,
  `etatProposition` et `numeroPagePrecedent` dans toutes les réponses de pages ; lancement refusé
  (`VERSION_A_VALIDER`) tant qu'une position reste à valider. Migration V9. Contrat dans
  [docs/API.md](docs/API.md) §3.2. Reste : essayer les seuils (80 %, 5 mots) sur de vrais cours.
- **UC19 « Suivre l'espace de stockage »** (QUIZZARD-214, feature `administration`) : `GET /api/admin/stockage`,
  `/contenus`, `/fichiers/orphelins` et `/journal` ; seuil `STOCKAGE_SEUIL_ALERTE`. Sans migration. Contrat dans
  [docs/API.md](docs/API.md) §3.8. À valider avec le client : taille d'un cours images comprises, délai de 24 h, 50
  actions. À vérifier sur le serveur de l'IUT : base et fichiers sur le même disque.

## MUST

- **Annuaire LDAP de l'UC1** : second adaptateur du port `AnnuaireComptes`, avec `503` `ANNUAIRE_INDISPONIBLE`. Bloqué :
  attribut ou groupe qui distingue un enseignant d'un étudiant, à obtenir de M. Groff. Remplace `COMPTES_PROVISOIRES`.
- Supprimer `SECURITE_OUVERTE` avec le profil `demo`, seul à en dépendre encore.
- `POST /api/public/sessions/{codeAcces}/reconnexion` : forme de la réponse à définir avec le front.
- Supprimer le profil `demo` : l'UC7 et l'UC8 sont fusionnées, il double maintenant l'UC7.
- PDF d'une version pour les étudiants (affichage du cours en séance) : la lecture enseignant est faite.
- Rapprocher `LectureFichiersCours` (UC3, lecture) et `StockageFichiers` (UC2, écriture) : l'UC2 est fusionnée.
- Purge des séances après leur durée de conservation (24 mois pour un quiz noté, 3 mois sinon, cahier §4.4) : la
  consultation (UC17) traite déjà une séance purgée comme inconnue, mais aucune tâche ne supprime encore les séances.
- UC4 : le dossier place `MotifReponse` dans `quiz/domain` ; le motif vit encore dans `seance/domain` (`Motif`,
  `ModeMotif`, `VerificateurMotif`), importé par `quiz`. À déplacer avec l'UC9 et l'UC16. De même,
  `Quiz.verifierPretALancer` (UC7) applique les mêmes règles de complétude que `ContenuQuestion.completude` mais sans
  l'appeler.
- Classement cumulé projeté (UC11, UC12) : `GET /api/sessions/{idSession}/classement` renvoie toujours le classement
  de la séance (`cumule = false`). À confirmer avec l'équipe front : comment E6 désigne le classement enregistré à
  projeter (la page porte `idClassement`), puis lire les lignes de l'UC10 (`ClassementCumule`).

## Essayer l'UC9 sans l'UC7 ni l'UC8 (profil `demo`)

Le profil crée au démarrage la séance `DEMO` (QCM, points à relier, réponse libre) et ouvre la première question.
Les routes de démonstration n'ont ni connexion ni CSRF : à lancer avec `SECURITE_OUVERTE=true`, jamais sur le serveur.

```bash
SECURITE_OUVERTE=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

- Jeton du participant : `jeton-demo`. Côté front, le déposer dans `sessionStorage` sous la clé
  `quizzard.jeton.DEMO`, puis ouvrir `http://localhost:5173/rejoindre/DEMO/question`.
- Ouvrir la question n (1 à 3) : `POST /api/demo/sessions/DEMO/questions/{n}` ; clore : `POST /api/demo/sessions/DEMO/cloture`.

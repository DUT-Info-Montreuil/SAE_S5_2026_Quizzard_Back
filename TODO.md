# TODO – back-end Quizzard

Reste à faire côté back-end, classé par priorité MoSCoW du cahier des charges. Le détail des tickets vit dans Jira ;
ce fichier donne la vue d'ensemble et se met à jour à chaque Sprint Review.

## Fait

- **UC9 « Répondre à une question »** (QUIZZARD-33) : `POST /api/public/sessions/{codeAcces}/reponses`,
  `GET .../etat`, envoi STOMP `/app/sessions/{idSession}/reponses`, contrôle du jeton à la connexion STOMP,
  répartition en direct vers l'enseignant. Contrat dans [docs/API.md](docs/API.md) §3.5 et §4.
- **UC3 « Insérer une page de quiz dans le cours »** (QUIZZARD-39) : `POST /api/cours/{idCours}/pages-quiz`,
  migration V2 (position des pages différée). Contrat dans [docs/API.md](docs/API.md) §3.2.
- **UC13 « Paramétrer le barème d'une question »** : `PUT /api/questions/{idQuestion}/bareme` ; `Bareme` déplacé
  de `seance/domain` vers `quiz/domain`. Contrat dans [docs/API.md](docs/API.md) §3.3.
- **Copie figée du barème** (migration V4, table `seance_question`) : remplie au lancement (UC7), lue par le calcul
  des points (UC9) et la correction (UC16) ; un barème modifié après coup ne touche plus une séance lancée ou passée.
- **UC16 « Corriger les réponses libres »** (feature `resultat`) : `GET .../questions/{idQuestion}/reponses-libres`,
  `POST .../motifs/test`, `PUT .../corrections` sous `/api/sessions/{idSession}`. Contrat dans
  [docs/API.md](docs/API.md) §3.7.
- **UC4 « Choisir le type de question »** : `GET`/`PUT /api/questions/{idQuestion}/contenu`, `POST /api/images`,
  `GET /api/images/{idImage}`, `POST /api/motifs/test` ; copie d'une question verrouillée modifiée ; sans migration.
  Contrat dans [docs/API.md](docs/API.md) §3.3.
- **Éditeur E3, pages insérées** : `GET /api/cours/{idCours}/versions/{idVersion}/pages`, `DELETE` et `PATCH`
  `/api/pages/{idPage}` (retirer, déplacer), `GET .../versions/{idVersion}/fichier` (PDF pour PDF.js).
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
  suivant (1, 2, 2, 3), affichés par ordre alphabétique (règle du client, appliquée aussi au message de l'UC7 et aux
  résultats de l'UC17). Reste côté front : relire `…/classement/moi` après chaque reconnexion STOMP.
- **UC14 « Configurer le déroulé du quiz »** : `GET`/`PUT /api/quiz/{idQuiz}/deroule` (mode noté, passage manuel ou
  automatique, affichage du cours, écrans intermédiaires par question avec leurs paramètres) ; action sensible
  `mode_quiz_modifie` ; écrans par défaut à la création d'une question (UC3). En séance : passage automatique compté
  depuis la clôture, `prochainPassage` dans `/etat` et `GET /api/sessions/{idSession}`, `parametres` dans `…/ecran`.
  Sans migration. Contrat dans [docs/API.md](docs/API.md) §3.3 et §3.4. Reste : le contenu des écrans dans
  `…/ecran` (bonne réponse, répartition, lignes du classement) prévu par le dossier ; aujourd'hui E5 les compose avec
  `…/correction` et `…/classement`. Côté front : appeler la route depuis E3, porter les écrans par question.

## MUST

- **UC1 « Se connecter »** (feature `compte`) : remplir le contexte Spring Security avec l'identifiant LDAP de
  l'enseignant, lu par `EnseignantConnecte`. En attendant, les tests simulent l'enseignant (`@WithMockUser`).
- `POST /api/public/sessions/{codeAcces}/reconnexion` : forme de la réponse à définir avec le front.
- Connexion STOMP de l'enseignant (feature `compte`) : aujourd'hui possible seulement avec `SECURITE_OUVERTE=true`.
- Supprimer le profil `demo` : l'UC7 et l'UC8 sont fusionnées, il double maintenant l'UC7.
- PDF d'une version pour les étudiants (affichage du cours en séance) : la lecture enseignant est faite.
- Rapprocher `LectureFichiersCours` (UC3, lecture) et `StockageFichiers` (UC2, écriture) : l'UC2 est fusionnée.
- Déroulement (UC7) : l'échéance d'une question ouverte se calcule encore avec la durée lue dans `question`
  (`QuizDeSeanceRepository.trouverPourSeance`), pas dans `seance_question`. Sans effet aujourd'hui (le barème ne se
  modifie pas pendant une séance), mais à aligner sur la copie figée.
- Purge des séances après leur durée de conservation (24 mois pour un quiz noté, 3 mois sinon, cahier §4.4) : la
  consultation (UC17) traite déjà une séance purgée comme inconnue, mais aucune tâche ne supprime encore les séances.
- UC4 : le dossier place `MotifReponse` dans `quiz/domain` ; le motif vit encore dans `seance/domain` (`Motif`,
  `ModeMotif`, `VerificateurMotif`), importé par `quiz`. À déplacer avec l'UC9 et l'UC16. De même,
  `Quiz.verifierPretALancer` (UC7) applique les mêmes règles de complétude que `ContenuQuestion.completude` mais sans
  l'appeler.
- UC4 : servir l'image d'une question aux étudiants pendant la séance (projeté et téléphones).
- UC10 « Créer un classement » : routes `/api/classements` (le dialogue d'insertion de l'UC11 lit
  `GET /api/classements`). Le classement cumulé (`cumule = true`, somme des quiz reliés) viendra avec elle ; à
  confirmer avec l'équipe front : comment E6 désigne le classement à cumuler (la page porte `idClassement`).

## Essayer l'UC9 sans l'UC7 ni l'UC8 (profil `demo`)

Le profil crée au démarrage la séance `DEMO` (QCM, points à relier, réponse libre) et ouvre la première question.
Les routes de démonstration n'ont ni connexion ni CSRF : à lancer avec `SECURITE_OUVERTE=true`, jamais sur le serveur.

```bash
SECURITE_OUVERTE=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

- Jeton du participant : `jeton-demo`. Côté front, le déposer dans `sessionStorage` sous la clé
  `quizzard.jeton.DEMO`, puis ouvrir `http://localhost:5173/rejoindre/DEMO/question`.
- Ouvrir la question n (1 à 3) : `POST /api/demo/sessions/DEMO/questions/{n}` ; clore : `POST /api/demo/sessions/DEMO/cloture`.

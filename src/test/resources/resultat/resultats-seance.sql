-- Jeu de test de l'UC17 : cours 5000 (archivé) de « enseignant.test » avec la séance notée terminée 5000, la séance
-- non notée terminée 5001 et la séance en cours 5002 ; cours 5002 du même enseignant sans séance ; cours 5001 et
-- séance terminée 5003 d'un autre enseignant. Remplace le déroulement d'une séance (UC7 à UC9).
TRUNCATE enseignant CASCADE;
DELETE FROM journal_evenement;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (5000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (5001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (5000, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, TRUE, 5000),
       (5001, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5001),
       (5002, 'Cours sans séance', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5000);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (5000, 1, 'v1.pdf', '/s/uc17-v1.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 5000),
       (5001, 1, 'v1.pdf', '/s/uc17-autre.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 5001);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (5000, 'Quiz réseaux', TRUE, 20, 'PROJETE_SEUL', TRUE, 5000),
       (5001, 'Quiz d''échauffement', FALSE, 20, 'PROJETE_SEUL', FALSE, 5000),
       (5002, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 5001);

-- Quiz 5000, dans l'ordre des pages : QCM 5001 (page 2), points à relier 5002 (page 4), réponse libre 5000 (page 6) ;
-- le QCM 5003 a été ajouté après la séance. Quiz 5001 : QCM 5004. Quiz 5002 : QCM 5005.
INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (5000, 'REPONSE_LIBRE', 'Quel protocole sert à l''annuaire ?', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5000),
       (5001, 'QCM', 'Quel port pour HTTP ?', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5000),
       (5002, 'POINTS_A_RELIER', 'Reliez protocole et port', NULL, 1000, TRUE, TRUE, TRUE, FALSE, 5000),
       (5003, 'QCM', 'Ajoutée après la séance', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 5000),
       (5004, 'QCM', 'Prêt ?', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5001),
       (5005, 'QCM', 'Question de l''autre', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5002);

INSERT INTO proposition (id_proposition, libelle, est_correcte, rang, id_question)
VALUES (5000, '80', TRUE, 1, 5001),
       (5001, '21', FALSE, 2, 5001),
       (5002, '22', FALSE, 3, 5001),
       (5003, 'Oui', TRUE, 1, 5004),
       (5004, 'Non', FALSE, 2, 5004),
       (5005, 'A', TRUE, 1, 5005),
       (5006, 'B', FALSE, 2, 5005);

INSERT INTO paire (id_paire, element_gauche, element_droit, id_question)
VALUES (5000, 'HTTP', '80', 5002),
       (5001, 'SSH', '22', 5002),
       (5002, 'FTP', '21', 5002);

INSERT INTO page_inseree (id_page, numero_page, ordre, valide, id_version, id_question)
VALUES (5000, 6, 0, TRUE, 5000, 5000),
       (5001, 2, 0, TRUE, 5000, 5001),
       (5002, 4, 0, TRUE, 5000, 5002),
       (5003, 1, 0, TRUE, 5000, 5003),
       (5004, 8, 0, TRUE, 5000, 5004),
       (5005, 1, 0, TRUE, 5001, 5005);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, date_lancement, date_cloture, position_courante,
                          id_quiz, id_version)
VALUES (5000, 'UC17-NOTEE', 'CLOTUREE', TRUE, TIMESTAMP '2026-10-06 10:00:00', TIMESTAMP '2026-10-06 10:15:00',
        3, 5000, 5000),
       (5001, 'UC17-LIBRE', 'CLOTUREE', FALSE, TIMESTAMP '2026-10-08 09:00:00', TIMESTAMP '2026-10-08 09:05:00',
        1, 5001, 5000),
       (5002, 'UC17-EN-COURS', 'EN_COURS', TRUE, LOCALTIMESTAMP, NULL, 1, 5000, 5000),
       (5003, 'UC17-AUTRE', 'CLOTUREE', FALSE, LOCALTIMESTAMP, LOCALTIMESTAMP, 1, 5002, 5001);

INSERT INTO seance_question (id_session, id_question, points_max, decroissance_temps, points_partiels, duree_sec,
                             position)
VALUES (5000, 5000, 1000, TRUE, FALSE, 20, 3),
       (5000, 5001, 1000, TRUE, FALSE, 20, 1),
       (5000, 5002, 1000, TRUE, TRUE, 20, 2),
       (5001, 5004, 1000, TRUE, FALSE, 20, 1),
       (5002, 5001, 1000, TRUE, FALSE, 20, 1),
       (5003, 5005, 1000, TRUE, FALSE, 20, 1);

-- Capybara et Loutre sont à égalité (1 800) : tous deux 1ers, Capybara affiché en premier (ordre alphabétique),
-- bien que Loutre ait répondu plus vite (15 s contre 20 s). Renard, 0 point, est 3e (rang suivant sauté).
-- Renard est entré en identité non vérifiée. Hibou joue la séance non notée : son identité ne doit jamais sortir.
INSERT INTO participant (id_participant, pseudonyme, identifiant_ldap, nom, prenom, identite_verifiee, score_total,
                         date_entree, jeton_reconnexion, derniere_activite, id_session)
VALUES (5000, 'Capybara', 'croux', 'Roux', 'Camille', TRUE, 1800, TIMESTAMP '2026-10-06 10:00:01',
        repeat('1', 64), LOCALTIMESTAMP, 5000),
       (5001, 'Loutre', 'lmartin', 'Martin', 'Lou', TRUE, 1800, TIMESTAMP '2026-10-06 10:00:02',
        repeat('2', 64), LOCALTIMESTAMP, 5000),
       (5002, 'Renard', NULL, NULL, NULL, FALSE, 0, TIMESTAMP '2026-10-06 10:00:03',
        repeat('3', 64), LOCALTIMESTAMP, 5000),
       (5003, 'Hibou', 'hpetit', 'Petit', 'Hugo', TRUE, 500, TIMESTAMP '2026-10-08 09:00:01',
        repeat('4', 64), LOCALTIMESTAMP, 5001),
       (5004, 'Intrus', NULL, NULL, NULL, FALSE, 0, LOCALTIMESTAMP, repeat('5', 64), LOCALTIMESTAMP, 5002);

INSERT INTO reponse (id_reponse, horodatage_serveur, temps_reponse_ms, texte_libre, points_calcules, points_finaux,
                     statut_correction, id_participant, id_question)
VALUES (5000, LOCALTIMESTAMP, 4000, NULL, 1000, 1000, 'SANS_OBJET', 5000, 5001),
       (5001, LOCALTIMESTAMP, 10000, NULL, 800, 800, 'SANS_OBJET', 5000, 5002),
       (5002, LOCALTIMESTAMP, 6000, 'annuaire', 0, 0, 'A_EXAMINER', 5000, 5000),
       (5003, LOCALTIMESTAMP, 2000, NULL, 0, 0, 'SANS_OBJET', 5001, 5001),
       (5004, LOCALTIMESTAMP, 8000, NULL, 400, 400, 'SANS_OBJET', 5001, 5002),
       (5005, LOCALTIMESTAMP, 5000, 'LDAP v3', 0, 1400, 'VALIDEE', 5001, 5000),
       (5006, LOCALTIMESTAMP, 3000, NULL, 0, 0, 'SANS_OBJET', 5002, 5002),
       (5007, LOCALTIMESTAMP, 1000, NULL, 500, 500, 'SANS_OBJET', 5003, 5004),
       (5008, LOCALTIMESTAMP, 1000, NULL, 1000, 1000, 'SANS_OBJET', 5004, 5001);

INSERT INTO reponse_choix (id_reponse, id_proposition)
VALUES (5000, 5000),
       (5003, 5001),
       (5007, 5003),
       (5008, 5000);

-- Capybara : toutes les paires ; Loutre : une sur trois ; Renard : aucune.
INSERT INTO reponse_lien (id_reponse, id_paire_gauche, id_paire_droite)
VALUES (5001, 5000, 5000), (5001, 5001, 5001), (5001, 5002, 5002),
       (5004, 5000, 5000), (5004, 5001, 5002), (5004, 5002, 5001),
       (5006, 5000, 5001), (5006, 5001, 5002), (5006, 5002, 5000);

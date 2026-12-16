-- Jeu de test de l'UC13 : questions de l'enseignant « enseignant.test » dans des quiz libres, en séance (préparée ou
-- en cours), dont la séance est terminée, archivés, ou d'un cours archivé ; et la question d'un autre enseignant.
-- Remplace la création des questions (UC4) et la connexion (UC1), pas encore codées.
TRUNCATE enseignant CASCADE;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (3000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (3001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (3000, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 3000),
       (3001, 'Cours archivé', LOCALTIMESTAMP, LOCALTIMESTAMP, TRUE, 3000),
       (3002, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 3001);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (3000, 1, 'v1.pdf', '/s/v1.pdf', 1, 12, repeat('e', 64), LOCALTIMESTAMP, 3000);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (3000, 'Quiz libre', FALSE, 20, 'PROJETE_SEUL', FALSE, 3000),
       (3001, 'Quiz en séance', FALSE, 20, 'PROJETE_SEUL', FALSE, 3000),
       (3002, 'Quiz lancé, première question pas ouverte', FALSE, 20, 'PROJETE_SEUL', FALSE, 3000),
       (3003, 'Quiz déjà joué', FALSE, 25, 'PROJETE_SEUL', FALSE, 3000),
       (3004, 'Quiz archivé', FALSE, 20, 'PROJETE_SEUL', TRUE, 3000),
       (3005, 'Quiz du cours archivé', FALSE, 20, 'PROJETE_SEUL', FALSE, 3001),
       (3006, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 3002);

INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (3000, 'QCM', 'QCM libre', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 3000),
       (3001, 'REPONSE_LIBRE', 'Réponse libre', 40, 1000, TRUE, FALSE, FALSE, FALSE, 3000),
       (3002, 'QCM', 'En séance', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 3001),
       (3003, 'QCM', 'Séance préparée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 3002),
       (3004, 'POINTS_A_RELIER', 'Déjà jouée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 3003),
       (3005, 'QCM', 'Quiz archivé', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 3004),
       (3006, 'QCM', 'Cours archivé', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 3005),
       (3007, 'QCM', 'De l''autre', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 3006),
       (3008, 'QCM', 'Archivée', NULL, 1000, TRUE, FALSE, FALSE, TRUE, 3000);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, position_courante, id_quiz, id_version)
VALUES (3000, 'UC13-EN-COURS', 'EN_COURS', FALSE, 1, 3001, 3000),
       (3001, 'UC13-PREPAREE', 'PREPAREE', FALSE, 0, 3002, 3000),
       (3002, 'UC13-CLOTUREE', 'CLOTUREE', FALSE, 1, 3003, 3000);

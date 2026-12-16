-- Jeu de test de l'UC14 : quiz de l'enseignant « enseignant.test » libre (avec écrans, sans écran, question archivée),
-- en séance (préparée ou en cours), archivé, d'un cours archivé ; et le quiz d'un autre enseignant.
-- Remplace la création des quiz (UC3) et la connexion (UC1).
TRUNCATE enseignant CASCADE;
DELETE FROM journal_evenement WHERE type_action = 'mode_quiz_modifie';

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (1400, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (1401, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (1400, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 1400),
       (1401, 'Cours archivé', LOCALTIMESTAMP, LOCALTIMESTAMP, TRUE, 1400),
       (1402, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 1401);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (1400, 1, 'v1.pdf', '/s/v1.pdf', 1, 12, repeat('d', 64), LOCALTIMESTAMP, 1400);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, passage_automatique, delai_passage_auto_sec,
                  affichage_cours, archive, id_cours)
VALUES (1400, 'Quiz libre', FALSE, 20, FALSE, NULL, 'PROJETE_SEUL', FALSE, 1400),
       (1401, 'Quiz en séance', FALSE, 20, FALSE, NULL, 'PROJETE_SEUL', FALSE, 1400),
       (1402, 'Quiz lancé, première question pas ouverte', FALSE, 20, FALSE, NULL, 'PROJETE_SEUL', FALSE, 1400),
       (1403, 'Quiz archivé', FALSE, 20, FALSE, NULL, 'PROJETE_SEUL', TRUE, 1400),
       (1404, 'Quiz du cours archivé', FALSE, 20, FALSE, NULL, 'PROJETE_SEUL', FALSE, 1401),
       (1405, 'Quiz de l''autre', FALSE, 20, FALSE, NULL, 'PROJETE_SEUL', FALSE, 1402),
       (1406, 'Quiz déjà joué, noté, automatique', TRUE, 20, TRUE, 10, 'AUSSI_ETUDIANTS', FALSE, 1400);

INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (1400, 'QCM', 'Avec écrans', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 1400),
       (1401, 'QCM', 'Sans écran', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 1400),
       (1402, 'QCM', 'Archivée', NULL, 1000, TRUE, FALSE, FALSE, TRUE, 1400),
       (1403, 'QCM', 'En séance', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 1401),
       (1404, 'QCM', 'Séance préparée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 1402),
       (1405, 'QCM', 'De l''autre', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 1405),
       (1406, 'QCM', 'Déjà jouée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 1406);

INSERT INTO ecran_intermediaire (id_ecran, type_ecran, rang, delai_apres_cloture_sec, parametres, id_question)
VALUES (1400, 'BONNE_REPONSE', 1, 0, '{}', 1400),
       (1401, 'CLASSEMENT', 2, 5, '{"nbLignes": 8}', 1400),
       (1402, 'REPARTITION', 1, 0, NULL, 1402),
       (1403, 'BONNE_REPONSE', 1, 0, '{}', 1406);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, position_courante, id_quiz, id_version)
VALUES (1400, 'UC14-EN-COURS', 'EN_COURS', FALSE, 1, 1401, 1400),
       (1401, 'UC14-PREPAREE', 'PREPAREE', FALSE, 0, 1402, 1400),
       (1402, 'UC14-CLOTUREE', 'CLOTUREE', TRUE, 1, 1406, 1400);

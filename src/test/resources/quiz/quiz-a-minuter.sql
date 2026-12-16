-- Jeu de test de l'UC5 : quiz de l'enseignant « enseignant.test » libre (deux questions, l'une avec sa propre durée,
-- et une question archivée), en séance (préparée ou en cours), dont la séance est terminée, archivé, ou d'un cours
-- archivé ; et le quiz d'un autre enseignant. Remplace la création des quiz et la connexion (UC1), pas encore codées.
TRUNCATE enseignant CASCADE;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (5000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (5001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (5000, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5000),
       (5001, 'Cours archivé', LOCALTIMESTAMP, LOCALTIMESTAMP, TRUE, 5000),
       (5002, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5001);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (5000, 1, 'v1.pdf', '/s/v1.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 5000);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (5000, 'Quiz libre', FALSE, 20, 'PROJETE_SEUL', FALSE, 5000),
       (5001, 'Quiz en séance', FALSE, 20, 'PROJETE_SEUL', FALSE, 5000),
       (5002, 'Quiz lancé, première question pas ouverte', FALSE, 20, 'PROJETE_SEUL', FALSE, 5000),
       (5003, 'Quiz déjà joué', FALSE, 25, 'PROJETE_SEUL', FALSE, 5000),
       (5004, 'Quiz archivé', FALSE, 20, 'PROJETE_SEUL', TRUE, 5000),
       (5005, 'Quiz du cours archivé', FALSE, 20, 'PROJETE_SEUL', FALSE, 5001),
       (5006, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 5002);

INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (5000, 'QCM', 'Sans durée propre', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 5000),
       (5001, 'REPONSE_LIBRE', 'Avec sa durée', 45, 1000, TRUE, FALSE, FALSE, FALSE, 5000),
       (5002, 'QCM', 'Archivée', NULL, 1000, TRUE, FALSE, FALSE, TRUE, 5000),
       (5003, 'QCM', 'En séance', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5001),
       (5004, 'QCM', 'Séance préparée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5002),
       (5005, 'QCM', 'Déjà jouée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 5003);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, position_courante, id_quiz, id_version)
VALUES (5000, 'UC5-EN-COURS', 'EN_COURS', FALSE, 1, 5001, 5000),
       (5001, 'UC5-PREPAREE', 'PREPAREE', FALSE, 0, 5002, 5000),
       (5002, 'UC5-CLOTUREE', 'CLOTUREE', FALSE, 1, 5003, 5000);

-- Copie figée au lancement de la séance terminée (V4) : changer la durée du quiz ensuite ne doit pas la toucher.
INSERT INTO seance_question (id_session, id_question, points_max, decroissance_temps, points_partiels, duree_sec,
                             position)
VALUES (5002, 5005, 1000, TRUE, FALSE, 25, 1);

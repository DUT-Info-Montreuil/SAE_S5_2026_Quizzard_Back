-- Jeu de test de l'UC19 : un cours à deux versions (le PDF de la première est supprimé) avec un quiz illustré et déjà
-- joué, un cours archivé sans séance, deux images sans question et un étudiant dont rien ne doit sortir.
TRUNCATE enseignant CASCADE;
TRUNCATE journal_evenement;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (5100, 'ldap.martin', 'Martin', 'Julie', 'LOCAL', LOCALTIMESTAMP),
       (5101, 'ldap.sansprenom', 'Durand', ' ', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (5100, 'CM 2 Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5100),
       (5101, 'Algorithmique', LOCALTIMESTAMP, LOCALTIMESTAMP, TRUE, 5101);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, date_suppression_fichier, id_cours)
VALUES (5100, 1, 'v1.pdf', NULL, 500000, 12, repeat('a', 64), LOCALTIMESTAMP, LOCALTIMESTAMP, 5100),
       (5101, 2, 'v2.pdf', 'cours/v2.pdf', 1000, 12, repeat('b', 64), LOCALTIMESTAMP, NULL, 5100),
       (5102, 1, 'algo.pdf', 'cours/algo.pdf', 40, 12, repeat('c', 64), LOCALTIMESTAMP, NULL, 5101);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (5100, 'Quiz révision S3', FALSE, 20, 'PROJETE_SEUL', FALSE, 5100),
       (5101, 'Quiz vide', FALSE, 20, 'PROJETE_SEUL', TRUE, 5101);

INSERT INTO question (id_question, type, enonce, points_max, decroissance_temps, points_partiels, archivee, id_quiz)
VALUES (5100, 'QCM', 'Illustrée puis archivée', 1000, TRUE, FALSE, TRUE, 5100),
       (5101, 'POINTS_A_RELIER', 'À relier', 1000, TRUE, FALSE, FALSE, 5100);

INSERT INTO image (id_image, nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur, empreinte,
                   date_ajout, date_suppression_fichier, id_enseignant, id_question)
VALUES (5100, 'question.png', 'images/question.png', 'image/png', 100, 4, 3, repeat('a', 64),
        LOCALTIMESTAMP - INTERVAL '2 days', NULL, 5100, 5100),
       (5101, 'proposition.png', 'images/proposition.png', 'image/png', 20, 4, 3, repeat('b', 64),
        LOCALTIMESTAMP - INTERVAL '2 days', NULL, 5100, NULL),
       (5102, 'gauche.png', 'images/gauche.png', 'image/png', 3, 4, 3, repeat('c', 64),
        LOCALTIMESTAMP - INTERVAL '2 days', NULL, 5100, NULL),
       (5103, 'droite.png', 'images/droite.png', 'image/png', 4, 4, 3, repeat('d', 64),
        LOCALTIMESTAMP - INTERVAL '2 days', NULL, 5100, NULL),
       (5104, 'supprimee.png', NULL, 'image/png', 9999, 4, 3, repeat('e', 64),
        LOCALTIMESTAMP - INTERVAL '2 days', LOCALTIMESTAMP, 5100, NULL),
       (5105, 'nom-donne-par-l-enseignant.png', 'images/libre.png', 'image/png', 70, 4, 3, repeat('f', 64),
        LOCALTIMESTAMP - INTERVAL '2 days', NULL, 5100, NULL),
       (5106, 'en-cours-d-edition.png', 'images/recente.png', 'image/png', 80, 4, 3, repeat('0', 64),
        LOCALTIMESTAMP, NULL, 5100, NULL);

INSERT INTO proposition (id_proposition, libelle, est_correcte, rang, id_question, id_image)
VALUES (5100, 'A', TRUE, 1, 5100, 5101),
       (5101, 'B', FALSE, 2, 5100, 5104);

INSERT INTO paire (id_paire, element_gauche, element_droit, id_question, id_image_gauche, id_image_droite)
VALUES (5100, 'IP', 'Réseau', 5101, 5102, 5103);

-- Seules les séances clôturées comptent.
INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, date_lancement, date_cloture, id_quiz, id_version)
VALUES (5100, 'STOCK-1', 'CLOTUREE', TRUE, TIMESTAMP '2026-06-19 09:00', TIMESTAMP '2026-06-19 09:30', 5100, 5101),
       (5101, 'STOCK-2', 'CLOTUREE', TRUE, TIMESTAMP '2026-09-12 10:00', TIMESTAMP '2026-09-12 10:15', 5100, 5101),
       (5102, 'STOCK-3', 'EN_COURS', TRUE, TIMESTAMP '2026-12-01 08:00', NULL, 5100, 5101);

INSERT INTO participant (id_participant, pseudonyme, identifiant_ldap, nom, prenom, identite_verifiee, score_total,
                         date_entree, jeton_reconnexion, derniere_activite, id_session)
VALUES (5100, 'PseudoEtudiant', 'ldap.etudiant', 'NomEtudiant', 'PrenomEtudiant', TRUE, 87654, LOCALTIMESTAMP,
        repeat('9', 64), LOCALTIMESTAMP, 5100);

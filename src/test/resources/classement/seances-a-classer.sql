-- Jeu de test du classement projeté (E6) : séance 5000 de « enseignant.test » en cours, question 3 ouverte ;
-- séance 5001 préparée (aucune question close) ; séance 5002 d'un autre enseignant. Remplace le déroulement d'une
-- séance (UC7 à UC9).
TRUNCATE enseignant CASCADE;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (5000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (5001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (5000, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5000),
       (5001, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 5001);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (5000, 1, 'v1.pdf', '/s/classement-v1.pdf', 1, 12, repeat('e', 64), LOCALTIMESTAMP, 5000),
       (5001, 1, 'v1.pdf', '/s/classement-autre.pdf', 1, 12, repeat('e', 64), LOCALTIMESTAMP, 5001);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (5000, 'Quiz réseaux', TRUE, 20, 'PROJETE_SEUL', FALSE, 5000),
       (5001, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 5001);

INSERT INTO question (id_question, type, enonce, points_max, decroissance_temps, points_partiels, id_quiz)
VALUES (5000, 'QCM', 'Q1', 1000, TRUE, FALSE, 5000),
       (5001, 'QCM', 'Q2', 1000, TRUE, FALSE, 5000),
       (5002, 'QCM', 'Q3', 1000, TRUE, FALSE, 5000);

-- Ordre de passage : Q1 (page 3), Q2 (page 5, rang 0), Q3 (page 5, rang 1), même si les identifiants des pages
-- sont dans un autre ordre.
INSERT INTO page_inseree (id_page, numero_page, ordre, valide, id_version, id_question)
VALUES (5002, 3, 0, TRUE, 5000, 5000),
       (5001, 5, 0, TRUE, 5000, 5001),
       (5000, 5, 1, TRUE, 5000, 5002);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, date_lancement, position_courante,
                          echeance_question, id_quiz, id_version)
VALUES (5000, 'CLASSEMENT-EN-COURS', 'EN_COURS', TRUE, LOCALTIMESTAMP, 3, LOCALTIMESTAMP + INTERVAL '1 hour',
        5000, 5000),
       (5001, 'CLASSEMENT-PREPAREE', 'PREPAREE', FALSE, NULL, 0, NULL, 5000, 5000),
       (5002, 'CLASSEMENT-AUTRE', 'EN_COURS', FALSE, LOCALTIMESTAMP, 1, NULL, 5001, 5001);

-- Q1 : Alice 1000, Bob 500, Chloé 0. Q2 : Alice 0, Bob 800, Chloé 900. Q3 (ouverte) : Chloé 1000, qui ne compte
-- pas encore. Après Q2 : Bob 1300 (1er, +1), Alice 1000 (2e, -1), Chloé 900 (3e, 0).
INSERT INTO participant (id_participant, pseudonyme, identifiant_ldap, nom, prenom, identite_verifiee, score_total,
                         date_entree, jeton_reconnexion, derniere_activite, id_session)
VALUES (5000, 'Alice', 'alice.l', 'Martin', 'Alice', TRUE, 1000, LOCALTIMESTAMP, repeat('a', 64), LOCALTIMESTAMP, 5000),
       (5001, 'Bob', 'bob.l', 'Durand', 'Bob', TRUE, 1300, LOCALTIMESTAMP, repeat('b', 64), LOCALTIMESTAMP, 5000),
       (5002, 'Chloé', 'chloe.l', 'Petit', 'Chloé', TRUE, 1900, LOCALTIMESTAMP, repeat('c', 64), LOCALTIMESTAMP, 5000),
       (5003, 'David', NULL, NULL, NULL, FALSE, 0, LOCALTIMESTAMP, repeat('d', 64), LOCALTIMESTAMP, 5001);

INSERT INTO reponse (horodatage_serveur, temps_reponse_ms, points_calcules, points_finaux, statut_correction,
                     id_participant, id_question)
VALUES (LOCALTIMESTAMP, 1000, 1000, 1000, 'SANS_OBJET', 5000, 5000),
       (LOCALTIMESTAMP, 2000, 500, 500, 'SANS_OBJET', 5001, 5000),
       (LOCALTIMESTAMP, 3000, 0, 0, 'SANS_OBJET', 5002, 5000),
       (LOCALTIMESTAMP, 5000, 0, 0, 'SANS_OBJET', 5000, 5001),
       (LOCALTIMESTAMP, 1000, 800, 800, 'SANS_OBJET', 5001, 5001),
       (LOCALTIMESTAMP, 1000, 900, 900, 'SANS_OBJET', 5002, 5001),
       (LOCALTIMESTAMP, 500, 1000, 1000, 'SANS_OBJET', 5002, 5002);

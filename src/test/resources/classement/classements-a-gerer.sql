-- Jeu de test de l'UC10 « Créer un classement et le relier à des quiz » (écran E4).
-- « enseignant.test » (6000) : cours 6000 (quiz 6000 noté, quiz 6001) et cours 6001 (quiz 6002) ;
-- « autre.enseignant » (6001) : cours 6002 (quiz 6003).
-- Classements : 6000 « Semestre 5 » (quiz 6000 et 6002, une page dans la version 6000) ; 6001 « Révisions »
-- (quiz 6001, une page juste après celle du 6000) ; 6002 d'un autre enseignant.
TRUNCATE enseignant CASCADE;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (6000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (6001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (6000, 'Programmation avancée', TIMESTAMP '2026-01-01 00:00', TIMESTAMP '2026-01-01 00:00', FALSE, 6000),
       (6001, 'Structures de données', TIMESTAMP '2026-01-01 00:00', TIMESTAMP '2026-01-01 00:00', FALSE, 6000),
       (6002, 'Cours d''un autre', TIMESTAMP '2026-01-01 00:00', TIMESTAMP '2026-01-01 00:00', FALSE, 6001);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (6000, 1, 'v1.pdf', 'cours/uc10-a.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 6000),
       (6001, 1, 'v1.pdf', 'cours/uc10-b.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 6001),
       (6002, 1, 'v1.pdf', 'cours/uc10-c.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 6002);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (6000, 'Quiz 1 · QCM', TRUE, 20, 'PROJETE_SEUL', FALSE, 6000),
       (6001, 'Quiz 2 · Réponse libre', FALSE, 20, 'PROJETE_SEUL', FALSE, 6000),
       (6002, 'Quiz 1 · Relier', FALSE, 20, 'PROJETE_SEUL', FALSE, 6001),
       (6003, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 6002);

INSERT INTO classement (id_classement, nom, id_enseignant)
VALUES (6000, 'Semestre 5', 6000),
       (6001, 'Révisions', 6000),
       (6002, 'Classement de l''autre', 6001);

INSERT INTO classement_quiz (id_classement, id_quiz)
VALUES (6000, 6000), (6000, 6002), (6001, 6001), (6002, 6003);

-- Deux pages de classement après la page 4 de la version 6000 : « Semestre 5 » (rang 0), « Révisions » (rang 1).
INSERT INTO page_inseree (id_page, numero_page, ordre, valide, id_version, id_classement)
VALUES (6000, 4, 0, TRUE, 6000, 6000),
       (6001, 4, 1, TRUE, 6000, 6001);

-- Séances : 6000 et 6003 closes (quiz 6000, noté), 6001 close (quiz 6002), 6002 en cours (quiz 6002, ne compte pas).
INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, date_lancement, date_cloture, position_courante,
                          echeance_question, id_quiz, id_version)
VALUES (6000, 'UC10-NOTE-1', 'CLOTUREE', TRUE, TIMESTAMP '2026-10-06 10:00', TIMESTAMP '2026-10-06 10:15', 1,
        NULL, 6000, 6000),
       (6003, 'UC10-NOTE-2', 'CLOTUREE', TRUE, TIMESTAMP '2026-11-06 10:00', TIMESTAMP '2026-11-06 10:15', 1,
        NULL, 6000, 6000),
       (6001, 'UC10-LIBRE', 'CLOTUREE', FALSE, TIMESTAMP '2026-10-13 10:00', TIMESTAMP '2026-10-13 10:15', 1,
        NULL, 6002, 6001),
       (6002, 'UC10-EN-COURS', 'EN_COURS', FALSE, TIMESTAMP '2026-12-09 10:00', NULL, 1, NULL, 6002, 6001);

-- Quiz 6000 (noté) : Alice (alice.l) 1000 puis, sous le pseudonyme « Lili », 500 ; Bob (bob.l) 800.
-- Quiz 6002 : Chloé 900, David 700 ; Zoé 5000 dans la séance en cours (ignorée).
-- Classement 6000 : Lili 1500, Chloé 900, Bob 800, David 700.
INSERT INTO participant (id_participant, pseudonyme, identifiant_ldap, nom, prenom, identite_verifiee, score_total,
                         date_entree, jeton_reconnexion, derniere_activite, id_session)
VALUES (6000, 'Alice', 'alice.l', 'Martin', 'Alice', TRUE, 1000, TIMESTAMP '2026-10-06 10:00', repeat('1', 64),
        LOCALTIMESTAMP, 6000),
       (6001, 'Bob', 'bob.l', 'Durand', 'Bob', TRUE, 800, TIMESTAMP '2026-10-06 10:01', repeat('2', 64),
        LOCALTIMESTAMP, 6000),
       (6002, 'Lili', 'alice.l', 'Martin', 'Alice', TRUE, 500, TIMESTAMP '2026-11-06 10:00', repeat('3', 64),
        LOCALTIMESTAMP, 6003),
       (6003, 'Chloé', NULL, NULL, NULL, FALSE, 900, TIMESTAMP '2026-10-13 10:00', repeat('4', 64),
        LOCALTIMESTAMP, 6001),
       (6004, 'David', NULL, NULL, NULL, FALSE, 700, TIMESTAMP '2026-10-13 10:01', repeat('5', 64),
        LOCALTIMESTAMP, 6001),
       (6005, 'Zoé', NULL, NULL, NULL, FALSE, 5000, TIMESTAMP '2026-12-09 10:00', repeat('6', 64),
        LOCALTIMESTAMP, 6002);

-- Jeu de test de l'UC16 : séance terminée 4000 de l'enseignant « enseignant.test » avec ses réponses libres, séance
-- en cours 4001, séance terminée 4002 d'un autre enseignant. Remplace le déroulement d'une séance (UC7 à UC9).
-- Le barème de la question 4000 a été modifié après la séance (2 000 points, sans décroissance) : la correction doit
-- lire la copie figée au lancement (1 000 points, décroissance, 30 s).
TRUNCATE enseignant CASCADE;
DELETE FROM journal_evenement WHERE type_action = 'reponses_libres_corrigees';

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (4000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (4001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (4000, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 4000),
       (4001, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 4001);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (4000, 1, 'v1.pdf', '/s/uc16-v1.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 4000),
       (4001, 1, 'v1.pdf', '/s/uc16-autre.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 4001);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (4000, 'Quiz réseaux', TRUE, 20, 'PROJETE_SEUL', FALSE, 4000),
       (4001, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 4001);

-- 4000 : réponse libre jouée ; 4001 : QCM joué ; 4002 : réponse libre du quiz, pas jouée dans la séance 4000 ;
-- 4003 : réponse libre de l'autre enseignant.
INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (4000, 'REPONSE_LIBRE', 'Quel protocole sert à l''annuaire ?', 30, 2000, FALSE, FALSE, TRUE, FALSE, 4000),
       (4001, 'QCM', 'Quel port pour HTTP ?', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 4000),
       (4002, 'REPONSE_LIBRE', 'Ajoutée après la séance', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 4000),
       (4003, 'REPONSE_LIBRE', 'Question de l''autre', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 4001);

INSERT INTO motif (motif, mode_motif, id_question)
VALUES ('ldap', 'SIMPLE', 4000),
       ('ldaps?', 'REGEX', 4000);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, date_lancement, date_cloture, position_courante,
                          id_quiz, id_version)
VALUES (4000, 'UC16-CLOTUREE', 'CLOTUREE', TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP, 2, 4000, 4000),
       (4001, 'UC16-EN-COURS', 'EN_COURS', TRUE, LOCALTIMESTAMP, NULL, 1, 4000, 4000),
       (4002, 'UC16-AUTRE', 'CLOTUREE', FALSE, LOCALTIMESTAMP, LOCALTIMESTAMP, 1, 4001, 4001);

INSERT INTO seance_question (id_session, id_question, points_max, decroissance_temps, points_partiels, duree_sec,
                             position)
VALUES (4000, 4000, 1000, TRUE, FALSE, 30, 1),
       (4000, 4001, 1000, TRUE, FALSE, 20, 2),
       (4001, 4000, 1000, TRUE, FALSE, 30, 1),
       (4002, 4003, 1000, TRUE, FALSE, 20, 1);

-- Scores : somme des points finaux (Alice 1000 + 500 au QCM).
INSERT INTO participant (id_participant, pseudonyme, identite_verifiee, score_total, date_entree, jeton_reconnexion,
                         derniere_activite, id_session)
VALUES (4000, 'Alice', TRUE, 1500, LOCALTIMESTAMP, repeat('1', 64), LOCALTIMESTAMP, 4000),
       (4001, 'Bob', TRUE, 900, LOCALTIMESTAMP, repeat('2', 64), LOCALTIMESTAMP, 4000),
       (4002, 'Chloé', TRUE, 0, LOCALTIMESTAMP, repeat('3', 64), LOCALTIMESTAMP, 4000),
       (4003, 'David', TRUE, 0, LOCALTIMESTAMP, repeat('4', 64), LOCALTIMESTAMP, 4000),
       (4004, 'Emma', TRUE, 0, LOCALTIMESTAMP, repeat('5', 64), LOCALTIMESTAMP, 4000),
       (4005, 'Fanny', TRUE, 0, LOCALTIMESTAMP, repeat('6', 64), LOCALTIMESTAMP, 4001);

-- Groupes une fois normalisés : « ldap » (Alice, Bob), « annuaire ldap » (Chloé, David), « smtp » (Emma).
INSERT INTO reponse (id_reponse, horodatage_serveur, temps_reponse_ms, texte_libre, points_calcules, points_finaux,
                     statut_correction, id_participant, id_question)
VALUES (4000, LOCALTIMESTAMP, 0, 'LDAP', 1000, 1000, 'ACCEPTEE_PAR_MOTIF', 4000, 4000),
       (4001, LOCALTIMESTAMP, 6000, '  ldap ', 900, 900, 'ACCEPTEE_PAR_MOTIF', 4001, 4000),
       (4002, LOCALTIMESTAMP, 12000, 'Annuaire LDAP', 0, 0, 'A_EXAMINER', 4002, 4000),
       (4003, LOCALTIMESTAMP, 3000, 'annuaire   ldap', 0, 0, 'A_EXAMINER', 4003, 4000),
       (4004, LOCALTIMESTAMP, 0, 'SMTP', 0, 0, 'A_EXAMINER', 4004, 4000),
       (4005, LOCALTIMESTAMP, 0, NULL, 500, 500, 'SANS_OBJET', 4000, 4001),
       (4006, LOCALTIMESTAMP, 0, 'smtp', 0, 0, 'A_EXAMINER', 4005, 4000);

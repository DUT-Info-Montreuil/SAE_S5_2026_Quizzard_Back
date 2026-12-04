-- Jeu de test de l'UC4 : questions de l'enseignant « enseignant.test » dans un quiz libre (dont une déjà jouée,
-- verrouillée, avec son image et un écran intermédiaire), dans un quiz en séance, archivées ou d'un autre enseignant ;
-- et des images : orphelines, déjà rattachées, d'un autre enseignant ou dont le fichier a été supprimé.
-- Remplace la connexion (UC1), pas encore codée.
TRUNCATE enseignant CASCADE;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (4000, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (4001, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (4000, 'Réseaux', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 4000),
       (4001, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 4001);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (4000, 1, 'v1.pdf', 'cours/v1.pdf', 1, 12, repeat('e', 64), LOCALTIMESTAMP, 4000),
       (4001, 2, 'v2.pdf', 'cours/v2.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 4000);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (4000, 'Quiz libre', FALSE, 20, 'PROJETE_SEUL', FALSE, 4000),
       (4001, 'Quiz en séance', FALSE, 20, 'PROJETE_SEUL', FALSE, 4000),
       (4002, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 4001);

INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (4000, 'QCM', '', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 4000),
       (4001, 'QCM', 'Avec points partiels', 30, 1500, FALSE, TRUE, FALSE, FALSE, 4000),
       (4002, 'QCM', 'Déjà jouée', 45, 800, TRUE, TRUE, TRUE, FALSE, 4000),
       (4003, 'QCM', 'En séance', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 4001),
       (4004, 'QCM', 'Archivée', NULL, 1000, TRUE, FALSE, FALSE, TRUE, 4000),
       (4005, 'QCM', 'De l''autre', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 4002),
       (4006, 'QCM', 'Illustrée', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 4000);

INSERT INTO proposition (id_proposition, libelle, est_correcte, rang, id_question)
VALUES (4000, 'Paris', TRUE, 1, 4002),
       (4001, 'Lyon', FALSE, 2, 4002),
       (4002, 'Vrai', TRUE, 1, 4001),
       (4003, 'Faux', FALSE, 2, 4001);

INSERT INTO ecran_intermediaire (type_ecran, rang, delai_apres_cloture_sec, id_question)
VALUES ('BONNE_REPONSE', 1, 5, 4002);

-- La question jouée est présentée par les deux versions ; la copie ne remplacera que celle de la dernière (v2).
INSERT INTO page_inseree (id_page, numero_page, ordre, valide, id_version, id_question)
VALUES (4000, 2, 0, TRUE, 4000, 4002),
       (4001, 2, 0, TRUE, 4001, 4002),
       (4002, 3, 0, TRUE, 4001, 4000);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, position_courante, id_quiz, id_version)
VALUES (4000, 'UC4-CLOTUREE', 'CLOTUREE', FALSE, 1, 4000, 4000),
       (4001, 'UC4-EN-COURS', 'EN_COURS', FALSE, 1, 4001, 4001);

INSERT INTO image (id_image, nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur, empreinte,
                   date_ajout, date_suppression_fichier, id_enseignant, id_question)
VALUES (4000, 'orpheline.png', 'images/orpheline.png', 'image/png', 10, 4, 3, repeat('a', 64), LOCALTIMESTAMP, NULL,
        4000, NULL),
       (4001, 'jouee.png', 'images/jouee.png', 'image/png', 10, 4, 3, repeat('b', 64), LOCALTIMESTAMP, NULL,
        4000, 4002),
       (4002, 'autre.png', 'images/autre.png', 'image/png', 10, 4, 3, repeat('c', 64), LOCALTIMESTAMP, NULL,
        4001, NULL),
       (4003, 'supprimee.png', NULL, 'image/png', 10, 4, 3, repeat('d', 64), LOCALTIMESTAMP, LOCALTIMESTAMP,
        4000, NULL),
       (4004, 'illustree.png', 'images/illustree.png', 'image/png', 10, 4, 3, repeat('e', 64), LOCALTIMESTAMP,
        NULL, 4000, 4006);

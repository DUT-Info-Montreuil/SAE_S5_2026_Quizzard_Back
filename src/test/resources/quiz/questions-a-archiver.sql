-- Jeu de test de l'archivage d'une question (DELETE /api/questions/{idQuestion}) : questions de l'enseignant
-- « enseignant.test » dans un quiz libre (dont une déjà jouée, verrouillée, illustrée et présentée par les deux
-- versions du cours), dans un quiz en séance, déjà archivée ou d'un autre enseignant.
-- Remplace la connexion (UC1), pas encore codée.
TRUNCATE enseignant CASCADE;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, date_creation)
VALUES (4100, 'enseignant.test', 'Test', 'Enseignant', 'LOCAL', LOCALTIMESTAMP),
       (4101, 'autre.enseignant', 'Autre', 'Enseignant', 'LOCAL', LOCALTIMESTAMP);

INSERT INTO cours (id_cours, titre, date_creation, date_modification, archive, id_enseignant)
VALUES (4100, 'Réseaux', TIMESTAMP '2026-01-01 08:00', TIMESTAMP '2026-01-01 08:00', FALSE, 4100),
       (4101, 'Cours d''un autre', LOCALTIMESTAMP, LOCALTIMESTAMP, FALSE, 4101);

INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (4100, 1, 'v1.pdf', 'cours/v1.pdf', 1, 12, repeat('e', 64), LOCALTIMESTAMP, 4100),
       (4101, 2, 'v2.pdf', 'cours/v2.pdf', 1, 12, repeat('f', 64), LOCALTIMESTAMP, 4100),
       (4102, 1, 'autre.pdf', 'cours/autre.pdf', 1, 12, repeat('a', 64), LOCALTIMESTAMP, 4101);

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, archive, id_cours)
VALUES (4100, 'Quiz libre', FALSE, 20, 'PROJETE_SEUL', FALSE, 4100),
       (4101, 'Quiz en séance', FALSE, 20, 'PROJETE_SEUL', FALSE, 4100),
       (4102, 'Quiz de l''autre', FALSE, 20, 'PROJETE_SEUL', FALSE, 4101);

INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      verrouillee, archivee, id_quiz)
VALUES (4100, 'QCM', 'Déjà jouée', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 4100),
       (4101, 'QCM', 'Voisine', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 4100),
       (4102, 'QCM', 'En séance', NULL, 1000, TRUE, FALSE, TRUE, FALSE, 4101),
       (4103, 'QCM', 'De l''autre', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 4102),
       (4104, 'QCM', 'Archivée', NULL, 1000, TRUE, FALSE, FALSE, TRUE, 4100);

INSERT INTO proposition (id_proposition, libelle, est_correcte, rang, id_question)
VALUES (4100, 'Paris', TRUE, 1, 4100),
       (4101, 'Lyon', FALSE, 2, 4100);

-- La question jouée est présentée par les deux versions ; seule la page de la dernière (v2) sera retirée. Sa voisine
-- est placée après elle, au même endroit de la v2 : son rang doit redevenir 0.
INSERT INTO page_inseree (id_page, numero_page, ordre, valide, id_version, id_question)
VALUES (4100, 2, 0, TRUE, 4100, 4100),
       (4101, 2, 0, TRUE, 4101, 4100),
       (4102, 2, 1, TRUE, 4101, 4101),
       (4103, 3, 0, TRUE, 4101, 4102),
       (4104, 1, 0, TRUE, 4102, 4103);

INSERT INTO session_quiz (id_session, code_acces, etat, est_notee, position_courante, id_quiz, id_version)
VALUES (4100, 'ARCH-CLOTUREE', 'CLOTUREE', FALSE, 1, 4100, 4100),
       (4101, 'ARCH-EN-COURS', 'EN_COURS', FALSE, 1, 4101, 4101);

INSERT INTO image (id_image, nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur, empreinte,
                   date_ajout, date_suppression_fichier, id_enseignant, id_question)
VALUES (4100, 'jouee.png', 'images/jouee.png', 'image/png', 10, 4, 3, repeat('b', 64), LOCALTIMESTAMP, NULL,
        4100, 4100);

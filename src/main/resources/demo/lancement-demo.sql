-- Données de démonstration de l'UC7 (profil Spring « demo-uc7 ») : un enseignant, un cours et un quiz de 3 questions,
-- que l'application ne sait pas encore créer (UC1, UC2, UC4). Jamais dans une migration (DATABASE.md §2).
-- Rejouable : les séances du quiz de démonstration sont supprimées (participants, réponses et corrections suivent par
-- ON DELETE CASCADE), puis chaque ligne de démonstration (identifiants 910000…) n'est créée que si elle n'existe pas
-- encore. Le reste n'est jamais supprimé : ce que les testeurs ajoutent au cours de démonstration (autres quiz, leurs
-- séances, images, cours importés) est conservé et ne peut plus bloquer le démarrage. Pour repartir des données
-- d'origine : base vide (deploy.sh --reset-db sur la réf dev).

DELETE FROM session_quiz WHERE id_quiz = 910000;

INSERT INTO enseignant (id_enseignant, identifiant_ldap, nom, prenom, origine_compte, role, date_creation)
VALUES (910000, 'demo.lancement', 'Démo', 'Lancement', 'LOCAL', 'ENSEIGNANT', LOCALTIMESTAMP)
ON CONFLICT (id_enseignant) DO NOTHING;

INSERT INTO cours (id_cours, titre, date_creation, date_modification, id_enseignant)
VALUES (910000, 'Réseaux (démo UC7)', LOCALTIMESTAMP, LOCALTIMESTAMP, 910000)
ON CONFLICT (id_cours) DO NOTHING;

-- Chemin RELATIF au dossier de stockage (le back refuse les chemins absolus) : le PDF de démo doit être déposé dans
-- <STOCKAGE_DOSSIER>/demo/demo-uc7.pdf.
INSERT INTO version_cours (id_version, numero, nom_fichier, chemin_stockage, taille_octets, nb_pages, empreinte,
                           date_import, id_cours)
VALUES (910000, 1, 'demo-uc7.pdf', 'demo/demo-uc7.pdf', 1, 10, repeat('0', 64), LOCALTIMESTAMP, 910000)
ON CONFLICT (id_version) DO NOTHING;

-- Bases créées avec l'ancienne version de ce script : chemin absolu, jamais lisible.
UPDATE version_cours SET chemin_stockage = 'demo/demo-uc7.pdf'
WHERE id_version = 910000 AND chemin_stockage = '/demo/demo-uc7.pdf';

INSERT INTO quiz (id_quiz, titre, est_note, duree_par_defaut_sec, affichage_cours, id_cours)
VALUES (910000, 'Quiz de démonstration UC7', FALSE, 30, 'PROJETE_SEUL', 910000)
ON CONFLICT (id_quiz) DO NOTHING;

INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                      id_quiz)
VALUES (910000, 'QCM', 'Quel protocole sert à l''annuaire de l''IUT ?', NULL, 1000, TRUE, FALSE, 910000),
       (910001, 'POINTS_A_RELIER', 'Relie chaque port à son protocole', 60, 1000, TRUE, TRUE, 910000),
       (910002, 'REPONSE_LIBRE', 'Quel protocole chiffre une page web ?', NULL, 1000, TRUE, FALSE, 910000)
ON CONFLICT (id_question) DO NOTHING;

INSERT INTO proposition (id_proposition, libelle, est_correcte, rang, id_question)
VALUES (910000, 'LDAP', TRUE, 0, 910000),
       (910001, 'SMTP', FALSE, 1, 910000),
       (910002, 'FTP', FALSE, 2, 910000),
       (910003, 'SSH', FALSE, 3, 910000)
ON CONFLICT (id_proposition) DO NOTHING;

INSERT INTO paire (id_paire, element_gauche, element_droit, id_question)
VALUES (910000, '80', 'HTTP', 910001),
       (910001, '53', 'DNS', 910001),
       (910002, '22', 'SSH', 910001)
ON CONFLICT (id_paire) DO NOTHING;

-- Tables sans identifiant fixe : lignes créées seulement si la question n'en a encore aucune.
INSERT INTO motif (motif, mode_motif, id_question)
SELECT m.motif, m.mode_motif, 910002
FROM (VALUES ('https', 'SIMPLE'), ('tls|ssl', 'REGEX')) AS m (motif, mode_motif)
WHERE NOT EXISTS (SELECT 1 FROM motif WHERE id_question = 910002);

INSERT INTO ecran_intermediaire (type_ecran, rang, delai_apres_cloture_sec, id_question)
SELECT e.type_ecran, e.rang, e.delai, 910000
FROM (VALUES ('BONNE_REPONSE', 0, 0), ('REPARTITION', 1, 5), ('CLASSEMENT', 2, 10)) AS e (type_ecran, rang, delai)
WHERE NOT EXISTS (SELECT 1 FROM ecran_intermediaire WHERE id_question = 910000);

INSERT INTO page_inseree (numero_page, ordre, valide, id_version, id_question)
SELECT p.numero_page, 0, TRUE, 910000, p.id_question
FROM (VALUES (2, 910000), (4, 910001), (6, 910002)) AS p (numero_page, id_question)
WHERE NOT EXISTS (SELECT 1 FROM page_inseree WHERE id_version = 910000);

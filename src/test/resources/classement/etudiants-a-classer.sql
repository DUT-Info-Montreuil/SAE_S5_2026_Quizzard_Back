-- Complément de « seances-a-classer.sql » pour l'UC12 (rang de l'étudiant et diffusion du classement projeté) :
-- jetons connus, une participante dans la séance d'un autre enseignant, propositions des QCM et barèmes figés
-- (seance_question), pour pouvoir clore la question 3 par le cas d'usage de l'UC7.
--
-- Rappel, séance 5000 (CLASSEMENT-EN-COURS), question 3 ouverte. Après Q2 : Bob 1300 (1er, +1), Alice 1000
-- (2e, -1), Chloé 900 (3e, 0). Chloé a déjà 1000 points à Q3, qui ne comptent pas encore.

-- Jetons en clair : « jeton-alice », « jeton-bob », « jeton-chloe », « jeton-david » ; seule l'empreinte est stockée.
UPDATE participant SET jeton_reconnexion = encode(sha256(convert_to('jeton-alice', 'UTF8')), 'hex')
 WHERE id_participant = 5000;
UPDATE participant SET jeton_reconnexion = encode(sha256(convert_to('jeton-bob', 'UTF8')), 'hex')
 WHERE id_participant = 5001;
UPDATE participant SET jeton_reconnexion = encode(sha256(convert_to('jeton-chloe', 'UTF8')), 'hex')
 WHERE id_participant = 5002;
UPDATE participant SET jeton_reconnexion = encode(sha256(convert_to('jeton-david', 'UTF8')), 'hex')
 WHERE id_participant = 5003;

-- Eve, dans la séance d'un autre enseignant (5002, CLASSEMENT-AUTRE) : son jeton ne vaut rien pour la séance 5000.
INSERT INTO participant (id_participant, pseudonyme, identite_verifiee, score_total, date_entree, jeton_reconnexion,
                         derniere_activite, id_session)
VALUES (5004, 'Eve', FALSE, 0, LOCALTIMESTAMP, encode(sha256(convert_to('jeton-eve', 'UTF8')), 'hex'),
        LOCALTIMESTAMP, 5002);

INSERT INTO proposition (id_proposition, libelle, est_correcte, rang, id_question)
VALUES (5000, 'LDAP', TRUE, 0, 5000),
       (5001, 'SMTP', FALSE, 1, 5000),
       (5002, 'DNS', TRUE, 0, 5001),
       (5003, 'FTP', FALSE, 1, 5001),
       (5004, 'SSH', TRUE, 0, 5002),
       (5005, 'HTTP', FALSE, 1, 5002);

INSERT INTO seance_question (id_session, id_question, points_max, decroissance_temps, points_partiels, duree_sec,
                             position)
VALUES (5000, 5000, 1000, TRUE, FALSE, 20, 1),
       (5000, 5001, 1000, TRUE, FALSE, 20, 2),
       (5000, 5002, 1000, TRUE, FALSE, 20, 3)
ON CONFLICT DO NOTHING;

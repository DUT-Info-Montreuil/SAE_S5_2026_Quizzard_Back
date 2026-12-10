-- =====================================================================================
-- V8 : position de chaque question figée au lancement d'une séance (QUIZZARD-138, UC7, UC17).
--
-- Les résultats d'une séance passée (UC17) relisaient l'ordre des questions dans page_inseree. Or modifier une
-- question déjà jouée (UC4) crée une copie qui la remplace dans les pages de la dernière version du cours : la question
-- jouée n'y figure plus et passait en fin de liste. La position est désormais copiée au lancement, comme le barème
-- (V4), et les résultats la lisent ici : modifier le quiz après coup ne change plus une séance passée.
-- =====================================================================================

ALTER TABLE seance_question ADD COLUMN position INT;

-- Séances lancées avant cette migration : l'ordre actuel des pages de la version présentée ; une question dont la
-- page a été remplacée depuis passe à la fin (meilleure reconstitution possible, aucun lien vers sa copie).
UPDATE seance_question sq
   SET position = r.position
  FROM (SELECT f.id_session, f.id_question,
               row_number() OVER (PARTITION BY f.id_session
                                  ORDER BY p.numero_page NULLS LAST, p.ordre NULLS LAST, f.id_question) AS position
          FROM seance_question f
          JOIN session_quiz s ON s.id_session = f.id_session
          LEFT JOIN page_inseree p ON p.id_version = s.id_version AND p.id_question = f.id_question) r
 WHERE sq.id_session = r.id_session AND sq.id_question = r.id_question;

ALTER TABLE seance_question
    ALTER COLUMN position SET NOT NULL,
    ADD CONSTRAINT ck_seance_question_position CHECK (position >= 1),
    ADD CONSTRAINT uq_seance_question_position UNIQUE (id_session, position);

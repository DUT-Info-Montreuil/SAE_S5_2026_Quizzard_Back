-- =====================================================================================
-- V4 : copie figée du barème de chaque question au lancement d'une séance
-- (UC7 « Lancer un quiz en séance », UC9 « Répondre à une question », UC13 « Paramétrer le barème »,
-- UC16 « Corriger les réponses libres »).
--
-- Au lancement, le serveur copie le barème et la durée effective (celle de la question, sinon celle du quiz) de
-- chaque question du quiz. Le calcul des points pendant la séance et la correction des réponses libres lisent cette
-- copie, jamais la table question : modifier le barème après coup (UC13) n'a aucun effet sur une séance lancée ou
-- passée, et une séance notée reste prouvable. La suppression d'une séance emporte sa copie (purge RGPD).
-- =====================================================================================

CREATE TABLE seance_question (
    id_session         BIGINT  NOT NULL REFERENCES session_quiz (id_session) ON DELETE CASCADE,
    id_question        BIGINT  NOT NULL REFERENCES question (id_question),
    points_max         INT     NOT NULL,
    decroissance_temps BOOLEAN NOT NULL,
    points_partiels    BOOLEAN NOT NULL,
    -- Durée effective : celle de la question, sinon la durée par défaut du quiz.
    duree_sec          INT     NOT NULL,
    PRIMARY KEY (id_session, id_question),
    CONSTRAINT ck_seance_question_points CHECK (points_max >= 0),
    CONSTRAINT ck_seance_question_duree  CHECK (duree_sec > 0)
);
CREATE INDEX ix_seance_question_question ON seance_question (id_question);

-- Séances lancées avant cette migration : la meilleure copie possible est le barème actuel des questions de la
-- version présentée.
INSERT INTO seance_question (id_session, id_question, points_max, decroissance_temps, points_partiels, duree_sec)
SELECT s.id_session, q.id_question, q.points_max, q.decroissance_temps, q.points_partiels,
       COALESCE(q.duree_sec, z.duree_par_defaut_sec)
  FROM session_quiz s
  JOIN quiz z ON z.id_quiz = s.id_quiz
  JOIN page_inseree p ON p.id_version = s.id_version
  JOIN question q ON q.id_question = p.id_question AND q.id_quiz = s.id_quiz;

-- Complète cours/cours-a-modifier.sql et cours/classements.sql : un second classement de « enseignant.test »,
-- relié aux deux quiz du cours 2000, et le classement de l'autre enseignant relié à son quiz.
INSERT INTO classement (id_classement, nom, id_enseignant)
VALUES (2002, 'Annuel', 2000);

INSERT INTO classement_quiz (id_classement, id_quiz)
VALUES (2002, 2000),
       (2002, 2001),
       (2001, 2002);

-- Complète cours-a-modifier.sql pour l'UC11 : un classement de « enseignant.test » et un classement d'un autre
-- enseignant. Remplace la création d'un classement (UC10), pas encore codée.
INSERT INTO classement (id_classement, nom, id_enseignant)
VALUES (2000, 'Classement du semestre', 2000),
       (2001, 'Classement de l''autre', 2001);

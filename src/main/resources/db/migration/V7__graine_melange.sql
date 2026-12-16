-- Points à relier : les éléments de gauche et de droite étaient envoyés aux étudiants avec l'identifiant de leur
-- paire, ce qui révélait la bonne association avant la clôture. Chaque colonne est désormais mélangée avec une graine
-- secrète, propre à la question dans la séance, et chaque élément est désigné par sa place dans sa colonne. La graine
-- ne sort jamais du serveur ; elle est tirée au hasard à l'insertion (séances déjà lancées comprises).
ALTER TABLE seance_question
    ADD COLUMN graine_melange BIGINT NOT NULL
        DEFAULT ('x' || substr(replace(gen_random_uuid()::text, '-', ''), 1, 16))::bit(64)::bigint;

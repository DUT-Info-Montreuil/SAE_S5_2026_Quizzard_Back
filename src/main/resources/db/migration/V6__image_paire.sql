-- UC4 (ticket 145) : chaque élément d'une paire « points à relier » peut avoir une image, comme une proposition de
-- QCM (V5). Les paires sont réécrites à chaque enregistrement du contenu : le lien est porté par la paire. Une image
-- n'illustre qu'un élément ; elle reste orpheline tant qu'elle n'est pas rattachée.
ALTER TABLE paire
    ADD COLUMN id_image_gauche BIGINT UNIQUE REFERENCES image (id_image),
    ADD COLUMN id_image_droite BIGINT UNIQUE REFERENCES image (id_image);

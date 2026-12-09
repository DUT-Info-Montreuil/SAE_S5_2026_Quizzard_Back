-- UC4 (ticket 145) : une proposition de QCM peut avoir une image. Les propositions sont réécrites à chaque
-- enregistrement du contenu : le lien est donc porté par la proposition, et non par l'image. Une image n'illustre
-- qu'une proposition ; elle reste orpheline tant qu'elle n'est pas rattachée.
ALTER TABLE proposition ADD COLUMN id_image BIGINT UNIQUE REFERENCES image (id_image);

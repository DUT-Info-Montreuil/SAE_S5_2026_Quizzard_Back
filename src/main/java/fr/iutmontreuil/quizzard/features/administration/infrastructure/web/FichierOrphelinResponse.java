package fr.iutmontreuil.quizzard.features.administration.infrastructure.web;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import fr.iutmontreuil.quizzard.features.administration.domain.FichierOrphelin;

/** Ligne de la liste des fichiers orphelins de E12. Taille en octets. */
record FichierOrphelinResponse(String idFichier, String nom, long taille, OffsetDateTime date) {

    static FichierOrphelinResponse de(FichierOrphelin f, ZoneId fuseau) {
        return new FichierOrphelinResponse(f.idFichier(), f.nom(), f.tailleOctets(),
                f.date().atZone(fuseau).toOffsetDateTime());
    }
}

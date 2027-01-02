package fr.iutmontreuil.quizzard.features.administration.infrastructure.web;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import fr.iutmontreuil.quizzard.features.administration.domain.Contenu;
import fr.iutmontreuil.quizzard.features.administration.domain.TypeContenu;

/** Ligne du tableau des contenus de E12. Taille en octets. */
record ContenuResponse(TypeContenu type, Long id, String titre, Integer numeroVersion, String enseignant, long taille,
                       int nombreSeances, OffsetDateTime dateDerniereSeance, boolean archive) {

    static ContenuResponse de(Contenu c, ZoneId fuseau) {
        return new ContenuResponse(c.type(), c.id(), c.titre(), c.numeroVersion(), c.enseignant(), c.tailleOctets(),
                c.nombreSeances(),
                c.dateDerniereSeance() == null ? null : c.dateDerniereSeance().atZone(fuseau).toOffsetDateTime(),
                c.archive());
    }
}

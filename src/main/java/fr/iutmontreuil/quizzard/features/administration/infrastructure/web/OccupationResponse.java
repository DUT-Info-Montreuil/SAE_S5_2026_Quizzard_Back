package fr.iutmontreuil.quizzard.features.administration.infrastructure.web;

import fr.iutmontreuil.quizzard.features.administration.domain.OccupationStockage;

/** Jauge de E12. Tailles en octets. */
record OccupationResponse(long totalOctets, long utiliseOctets, long historiqueSeancesOctets, long orphelinsOctets,
                          int seuilAlertePourcent, boolean alerte) {

    static OccupationResponse de(OccupationStockage o) {
        return new OccupationResponse(o.totalOctets(), o.utiliseOctets(), o.historiqueSeancesOctets(),
                o.orphelinsOctets(), o.seuil().pourcentage(), o.alerte());
    }
}

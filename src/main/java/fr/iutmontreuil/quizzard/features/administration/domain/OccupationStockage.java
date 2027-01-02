package fr.iutmontreuil.quizzard.features.administration.domain;

/** Place occupée sur le disque du stockage, avec la part de l'historique des séances et celle des orphelins. */
public record OccupationStockage(long totalOctets, long utiliseOctets, long historiqueSeancesOctets,
                                 long orphelinsOctets, SeuilAlerte seuil) {

    /** Vrai dès que l'espace utilisé atteint le seuil. Calcul en {@code double} : un disque réseau peut annoncer 8 Eo. */
    public boolean alerte() {
        return totalOctets > 0 && 100.0 * utiliseOctets >= (double) seuil.pourcentage() * totalOctets;
    }
}

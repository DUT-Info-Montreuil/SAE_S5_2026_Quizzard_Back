package fr.iutmontreuil.quizzard.features.seance.domain;

/**
 * Applique un motif à un texte déjà normalisé. Interface du domaine, implémentée en infrastructure par un moteur
 * d'expressions régulières à temps linéaire (DESIGN.md §5) : le domaine ne dépend d'aucune bibliothèque.
 */
@FunctionalInterface
public interface VerificateurMotif {

    /** Vrai si le motif accepte le texte normalisé. Un motif invalide n'accepte rien. */
    boolean accepte(Motif motif, String texteNormalise);

    /**
     * Vrai si le motif peut être enregistré ou testé : 500 caractères au plus et, pour une expression régulière, une
     * syntaxe que le moteur compile. Par défaut, seule la longueur est contrôlée.
     */
    default boolean estValide(Motif motif) {
        return motif.motif() != null && !motif.motif().isBlank() && motif.motif().length() <= Motif.LONGUEUR_MAX;
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

/**
 * Paire attendue d'une question « points à relier » jouée en séance. L'association reste secrète jusqu'à la clôture.
 *
 * @param aImageGauche vrai si l'élément de gauche a une image (ticket 145) : son texte peut alors être vide ; de même
 *                     pour {@code aImageDroite}
 */
public record PaireDeSeance(Long idPaire, String elementGauche, String elementDroit, boolean aImageGauche,
                            boolean aImageDroite) {

    /** Paire sans image. */
    public PaireDeSeance(Long idPaire, String elementGauche, String elementDroit) {
        this(idPaire, elementGauche, elementDroit, false, false);
    }
}

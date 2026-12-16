package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Paire attendue d'une question « points à relier » (UC4) : l'élément de gauche va avec celui de droite. Chaque
 * élément a du texte, une image (ticket 145), ou les deux.
 *
 * @param idImageGauche image de l'élément de gauche, ou {@code null}
 * @param idImageDroite image de l'élément de droite, ou {@code null}
 */
public record PaireSaisie(String elementGauche, String elementDroit, Long idImageGauche, Long idImageDroite) {

    /** Paire sans image. */
    public PaireSaisie(String elementGauche, String elementDroit) {
        this(elementGauche, elementDroit, null, null);
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

/**
 * Proposition d'un QCM joué en séance. {@code estCorrecte} reste sur le serveur jusqu'à la clôture.
 *
 * @param aImage vrai si la proposition a une image (ticket 145) : son libellé peut alors être vide
 */
public record PropositionDeSeance(Long idProposition, String libelle, boolean estCorrecte, int rang, boolean aImage) {

    /** Proposition sans image. */
    public PropositionDeSeance(Long idProposition, String libelle, boolean estCorrecte, int rang) {
        this(idProposition, libelle, estCorrecte, rang, false);
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Proposition d'un QCM (UC4) : son libellé, si c'est une bonne réponse et son image éventuelle. Le rang est sa place
 * dans la liste.
 *
 * @param idImage image de la proposition, ou {@code null}
 */
public record PropositionSaisie(String libelle, boolean estCorrecte, Long idImage) {

    /** Proposition sans image. */
    public PropositionSaisie(String libelle, boolean estCorrecte) {
        this(libelle, estCorrecte, null);
    }
}

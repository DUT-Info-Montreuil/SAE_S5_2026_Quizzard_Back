package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Proposition d'un QCM (UC4) : son libellé et si c'est une bonne réponse. Le rang est sa place dans la liste.
 */
public record PropositionSaisie(String libelle, boolean estCorrecte) {
}

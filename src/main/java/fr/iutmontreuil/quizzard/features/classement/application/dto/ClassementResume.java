package fr.iutmontreuil.quizzard.features.classement.application.dto;

/**
 * Ligne de « Mes classements », lue par le dialogue d'insertion d'une page de classement (UC11).
 *
 * @param nbQuiz  quiz reliés au classement
 * @param nbCours cours distincts de ces quiz
 */
public record ClassementResume(Long idClassement, String nom, int nbQuiz, int nbCours) {
}

package fr.iutmontreuil.quizzard.features.classement.application.dto;

/**
 * Quiz relié à un classement, dans le détail d'E4.
 *
 * @param nombreSeances séances closes de ce quiz, prises en compte dans le classement
 */
public record QuizDuClassement(Long idQuiz, String titre, boolean archive, Long idCours, String titreCours,
                               int nombreSeances) {
}

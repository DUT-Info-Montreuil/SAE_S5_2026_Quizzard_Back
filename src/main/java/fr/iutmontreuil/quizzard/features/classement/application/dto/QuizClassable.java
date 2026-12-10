package fr.iutmontreuil.quizzard.features.classement.application.dto;

/**
 * Case à cocher d'E4 (élément 4) : un quiz de l'enseignant.
 *
 * @param nombreParticipants personnes distinctes ayant joué ce quiz dans une séance close
 */
public record QuizClassable(Long idQuiz, String titre, boolean archive, int nombreParticipants) {
}

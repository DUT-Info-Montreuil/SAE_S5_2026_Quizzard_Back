package fr.iutmontreuil.quizzard.features.seance.application.dto;

/**
 * État de la séance pour un étudiant (UC9). Score et rang sont ceux de la dernière question close (QUIZZARD-84) :
 * les points d'une question encore ouverte n'y entrent pas.
 *
 * @param question           question ouverte, ou {@code null} s'il n'y en a pas
 * @param scoreTotal         score à la dernière clôture
 * @param rang               rang à la dernière clôture (1 pour le premier), ou {@code null} avant la première clôture
 * @param nombreParticipants participants de la séance
 */
public record EtatSeanceEtudiant(QuestionPourEtudiant question, boolean dejaRepondu, int scoreTotal, Integer rang,
                                 int nombreParticipants) {
}

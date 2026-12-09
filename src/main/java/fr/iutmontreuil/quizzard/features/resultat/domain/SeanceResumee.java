package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.time.LocalDateTime;

/**
 * Séance terminée dans l'historique d'un cours (UC17, E10 élément 1).
 *
 * @param estNote        mode noté de la séance, figé au lancement
 * @param nbParticipants participants entrés dans la séance, qu'ils aient répondu ou non
 */
public record SeanceResumee(Long idSession, LocalDateTime dateCloture, Long idQuiz, String titreQuiz, boolean estNote,
                            int nbParticipants) {
}

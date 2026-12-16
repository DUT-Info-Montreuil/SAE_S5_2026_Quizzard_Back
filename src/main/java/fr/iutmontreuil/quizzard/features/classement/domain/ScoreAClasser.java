package fr.iutmontreuil.quizzard.features.classement.domain;

import java.time.LocalDateTime;

/**
 * Score d'un participant tel que lu en base, avant d'être ramené à la dernière clôture.
 *
 * @param scoreTotal               score enregistré, question ouverte comprise
 * @param tempsTotalMs             somme des temps de toutes ses réponses, question ouverte comprise
 * @param pointsQuestionOuverte    points déjà obtenus à la question encore ouverte (0 sans réponse ou sans question)
 * @param tempsQuestionOuverteMs   temps de sa réponse à la question encore ouverte
 * @param aReponduDerniereCloture  vrai s'il a répondu à la dernière question close
 * @param pointsDerniereCloture    points obtenus à la dernière question close
 * @param tempsDerniereClotureMs   temps de sa réponse à la dernière question close
 */
public record ScoreAClasser(
        Long idParticipant,
        String pseudonyme,
        int scoreTotal,
        long tempsTotalMs,
        LocalDateTime dateEntree,
        int pointsQuestionOuverte,
        long tempsQuestionOuverteMs,
        boolean aReponduDerniereCloture,
        int pointsDerniereCloture,
        long tempsDerniereClotureMs) {
}

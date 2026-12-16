package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import fr.iutmontreuil.quizzard.features.quiz.domain.Completude;

/**
 * Résultat du choix du type et de la saisie du contenu d'une question (UC4), ou de sa lecture.
 *
 * @param idQuestionRemplacee question verrouillée remplacée par la copie {@code contenu.idQuestion()}, ou
 *                            {@code null} si la question a été modifiée sur place
 * @param completude          ce qui manque pour que la question puisse être jouée
 * @param pointsPartielsDesactives vrai si les points partiels ont été remis à faux (passage en réponse libre)
 */
public record ContenuDefini(ContenuLu contenu, Long idQuestionRemplacee, Completude completude,
                            boolean pointsPartielsDesactives) {
}

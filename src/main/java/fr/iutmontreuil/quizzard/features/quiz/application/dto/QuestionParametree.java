package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAParametrer;

/**
 * Résultat du paramétrage (UC13) : le barème enregistré et la durée, pour l'aperçu de E3.
 *
 * @param dureeSec          durée propre de la question, ou {@code null} si elle reprend celle du quiz
 * @param dureeEffectiveSec durée appliquée en séance : celle de la question, sinon celle du quiz
 */
public record QuestionParametree(Long idQuestion, Bareme bareme, Integer dureeSec, int dureeEffectiveSec) {

    public static QuestionParametree de(QuestionAParametrer question) {
        return new QuestionParametree(question.idQuestion(), question.bareme(), question.duree().secondes(),
                question.dureeEffectiveSec());
    }
}

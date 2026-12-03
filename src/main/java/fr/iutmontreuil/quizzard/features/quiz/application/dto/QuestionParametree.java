package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAParametrer;

/**
 * Barème d'une question (UC13), lu ou enregistré, pour le formulaire et l'aperçu de E3.
 *
 * @param dureeSec          durée propre de la question, ou {@code null} si elle reprend celle du quiz
 * @param dureeEffectiveSec durée appliquée en séance : celle de la question, sinon celle du quiz
 * @param modifiable        faux si une séance du quiz est en cours : un enregistrement serait refusé ({@code 409})
 */
public record QuestionParametree(Long idQuestion, Bareme bareme, Integer dureeSec, int dureeEffectiveSec,
                                 boolean modifiable) {

    public static QuestionParametree de(QuestionAParametrer question) {
        return new QuestionParametree(question.idQuestion(), question.bareme(), question.duree().secondes(),
                question.dureeEffectiveSec(), question.estModifiable());
    }
}

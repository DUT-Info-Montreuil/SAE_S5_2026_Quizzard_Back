package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.util.Map;

import fr.iutmontreuil.quizzard.features.quiz.domain.Deroule;
import fr.iutmontreuil.quizzard.features.quiz.domain.SequenceEcrans;

/**
 * Déroulé d'un quiz (UC14), lu ou enregistré, pour la barre du quiz de E3 (éléments 14 à 17).
 *
 * @param ecransParQuestion écrans par identifiant de question : toutes les questions à la lecture, les questions
 *                          envoyées après un enregistrement
 * @param modeModifie       vrai si l'enregistrement a changé le mode noté (toujours faux à la lecture)
 * @param modifiable        faux si une séance du quiz est en cours : un enregistrement serait refusé ({@code 409})
 */
public record DerouleConfigure(Long idQuiz, Deroule deroule, Map<Long, SequenceEcrans> ecransParQuestion,
                               boolean modeModifie, boolean modifiable) {
}

package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;
import java.util.Map;

/**
 * Déroulé d'un quiz (UC14), lu ou enregistré : barre du quiz de E3 (éléments 14 à 17) et écrans des questions.
 *
 * @param delaiPassageAutoSec délai du passage automatique, {@code null} en manuel
 * @param ecransParQuestion   toutes les questions à la lecture ; les questions envoyées après un enregistrement
 * @param modeModifie         vrai si l'enregistrement a changé le mode noté
 * @param modifiable          faux si une séance du quiz est en cours : E3 grise les éléments 14 à 17
 */
record DerouleResponse(Long idQuiz, boolean estNote, boolean passageAutomatique, Integer delaiPassageAutoSec,
                       String affichageCours, List<EcransQuestionResponse> ecransParQuestion, boolean modeModifie,
                       boolean modifiable) {

    record EcransQuestionResponse(Long idQuestion, List<EcranResponse> ecrans) {
    }

    record EcranResponse(String typeEcran, int rang, int delaiApresClotureSec, Map<String, Object> parametres) {
    }
}

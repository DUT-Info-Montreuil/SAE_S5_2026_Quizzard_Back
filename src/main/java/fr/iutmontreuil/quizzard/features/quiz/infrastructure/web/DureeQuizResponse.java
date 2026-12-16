package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.DureesQuiz;

/**
 * Durées d'un quiz (UC5), lues ou enregistrées : formulaire de E3 (élément 8) et aperçu (élément 4).
 *
 * @param dureeParDefautSec durée des questions qui n'ont pas la leur
 * @param questions         durée de chaque question non archivée du quiz, par identifiant
 * @param modifiable        faux si une séance du quiz est en cours : E3 grise « Enregistrer »
 */
record DureeQuizResponse(Long idQuiz, int dureeParDefautSec, List<Question> questions, boolean modifiable) {

    /**
     * @param dureeSec          durée propre de la question, ou {@code null} si elle reprend celle du quiz
     * @param dureeEffectiveSec durée appliquée en séance : celle de la question, sinon celle du quiz
     */
    record Question(Long idQuestion, Integer dureeSec, int dureeEffectiveSec) {
    }

    static DureeQuizResponse de(DureesQuiz durees) {
        List<Question> questions = durees.questions().stream()
                .map(q -> new Question(q.idQuestion(), q.dureeSec(), q.dureeEffectiveSec()))
                .toList();
        return new DureeQuizResponse(durees.idQuiz(), durees.dureeParDefautSec(), questions, durees.modifiable());
    }
}

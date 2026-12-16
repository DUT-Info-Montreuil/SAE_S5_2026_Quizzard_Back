package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter;

/**
 * Durées d'un quiz (UC5), lues ou enregistrées, pour le formulaire et l'aperçu de E3.
 *
 * @param questions  durée de chaque question non archivée du quiz, par identifiant
 * @param modifiable faux si une séance du quiz est en cours : un enregistrement serait refusé ({@code 409})
 */
public record DureesQuiz(Long idQuiz, int dureeParDefautSec, List<DureeDeQuestion> questions, boolean modifiable) {

    /**
     * @param dureeSec          durée propre de la question, ou {@code null} si elle reprend celle du quiz
     * @param dureeEffectiveSec durée appliquée en séance : celle de la question, sinon celle du quiz
     */
    public record DureeDeQuestion(Long idQuestion, Integer dureeSec, int dureeEffectiveSec) {
    }

    public DureesQuiz {
        questions = List.copyOf(questions);
    }

    public static DureesQuiz de(QuizAMinuter quiz) {
        List<DureeDeQuestion> questions = quiz.questions().stream()
                .map(q -> new DureeDeQuestion(q.idQuestion(), q.duree().secondes(), quiz.dureeEffectiveSec(q)))
                .toList();
        return new DureesQuiz(quiz.idQuiz(), quiz.dureeParDefaut().secondes(), questions, quiz.estModifiable());
    }
}

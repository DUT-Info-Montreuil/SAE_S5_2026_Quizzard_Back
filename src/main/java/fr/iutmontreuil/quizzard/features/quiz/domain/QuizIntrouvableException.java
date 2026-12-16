package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Quiz inexistant, archivé, d'un cours archivé ou d'un autre enseignant : 404 {@code QUIZ_INTROUVABLE} (UC14). Un
 * quiz d'un autre enseignant reçoit la même réponse, pour ne pas révéler son existence.
 */
public class QuizIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "QUIZ_INTROUVABLE";

    public QuizIntrouvableException() {
        super("Quiz introuvable : rechargez l'éditeur.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

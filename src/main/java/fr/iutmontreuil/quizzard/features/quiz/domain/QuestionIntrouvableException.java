package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Question inexistante, archivée, ou d'un quiz qui n'appartient pas à l'enseignant connecté : 404
 * {@code QUESTION_INTROUVABLE}. Une question d'un autre enseignant reçoit la même réponse, pour ne pas révéler son
 * existence.
 */
public class QuestionIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "QUESTION_INTROUVABLE";

    public QuestionIntrouvableException() {
        super("Question introuvable : rechargez l'éditeur.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

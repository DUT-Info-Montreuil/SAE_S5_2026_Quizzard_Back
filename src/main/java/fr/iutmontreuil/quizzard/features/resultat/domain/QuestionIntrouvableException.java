package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/** La question n'a pas été jouée dans la séance (hors du quiz, ou inexistante) : 404 {@code QUESTION_INTROUVABLE}. */
public class QuestionIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "QUESTION_INTROUVABLE";

    public QuestionIntrouvableException() {
        super("Question introuvable.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

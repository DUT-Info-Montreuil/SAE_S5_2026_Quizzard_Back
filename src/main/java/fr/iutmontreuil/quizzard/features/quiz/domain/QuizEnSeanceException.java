package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/** Une séance du quiz est lancée et pas encore terminée : 409 {@code QUIZ_EN_SEANCE} (UC13). */
public class QuizEnSeanceException extends ExceptionConflit {

    public static final String CODE = "QUIZ_EN_SEANCE";

    public QuizEnSeanceException() {
        super("Ce quiz est en cours de séance : réessayez après sa clôture.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.cours.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/** Une séance d'un quiz du cours est préparée ou en cours : 409. Code {@code QUIZ_EN_SEANCE} (UC6). */
public class CoursEnSeanceException extends ExceptionConflit {

    public CoursEnSeanceException() {
        super("Une séance est en cours : réessayez après sa clôture.");
    }

    @Override
    public String code() {
        return QuizEnSeanceException.CODE;
    }
}

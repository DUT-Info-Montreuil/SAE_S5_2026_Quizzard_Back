package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * Réponse refusée parce qu'aucune question n'attend de réponse : séance terminée, ou question visée qui n'est pas la
 * question ouverte. 409, code {@code QUESTION_CLOSE} (UC9, tableau des cas d'erreur). Le message dit laquelle des
 * deux causes (QUIZZARD-87) ; une séance pas encore démarrée a sa propre exception ({@link SeanceNonDemarreeException}).
 */
public class QuestionCloseException extends ExceptionConflit {

    public static final String CODE = "QUESTION_CLOSE";

    private QuestionCloseException(String message) {
        super(message);
    }

    /** La séance est terminée : plus aucune réponse n'est acceptée. */
    public static QuestionCloseException seanceTerminee() {
        return new QuestionCloseException("Cette session est terminée.");
    }

    /** La séance est en cours, mais la question visée n'est pas celle qui attend des réponses. */
    public static QuestionCloseException autreQuestion() {
        return new QuestionCloseException("Cette question n'attend plus de réponse.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

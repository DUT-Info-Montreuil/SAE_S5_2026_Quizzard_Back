package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/** La question n'est pas à réponse libre : 422 {@code QUESTION_NON_LIBRE} (UC16). */
public class QuestionNonLibreException extends ExceptionDonneesInvalides {

    public static final String CODE = "QUESTION_NON_LIBRE";

    public QuestionNonLibreException() {
        super("Seules les réponses libres se corrigent.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

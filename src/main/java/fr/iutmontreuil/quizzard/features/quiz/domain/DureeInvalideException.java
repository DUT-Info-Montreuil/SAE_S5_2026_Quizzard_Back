package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/** Durée maximale hors de [10 s, 600 s] (UC13) : 422 {@code DUREE_INVALIDE}, sur le champ {@code dureeSec}. */
public class DureeInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "DUREE_INVALIDE";

    public DureeInvalideException() {
        super("dureeSec", "La durée va de 10 s à 10 min.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

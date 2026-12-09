package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Durée maximale hors de [10 s, 600 s] : 422 {@code DUREE_INVALIDE}. Porte sur le champ {@code dureeSec} pour la durée
 * d'une question (UC13), sur {@code dureeParDefautSec} pour celle du quiz (UC5).
 */
public class DureeInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "DUREE_INVALIDE";

    /** Durée d'une question, champ {@code dureeSec}. */
    public DureeInvalideException() {
        this("dureeSec");
    }

    /** @param champ champ fautif de la requête */
    public DureeInvalideException(String champ) {
        super(champ, "La durée va de 10 s à 10 min.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Motif testé trop long (plus de 500 caractères) ou qui ne se compile pas : 422 {@code MOTIF_INVALIDE} sur le champ
 * {@code motif} (UC16).
 */
public class MotifInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "MOTIF_INVALIDE";

    public MotifInvalideException() {
        super("motif", "Motif invalide : 500 caractères au plus, syntaxe correcte.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Expression régulière d'un motif qui ne compile pas (UC4) : 422 {@code MOTIF_INVALIDE}, sur le champ du motif
 * ({@code motifs[0].motif}, ou {@code motif} pour le test d'un exemple).
 */
public class MotifInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "MOTIF_INVALIDE";

    public MotifInvalideException(String champ) {
        super(champ, "Ce motif n'est pas une expression régulière valide.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

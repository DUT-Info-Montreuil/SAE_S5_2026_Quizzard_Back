package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Barème refusé (UC13) : 422 {@code BAREME_INVALIDE}, sur le champ fautif ({@code pointsMax} ou
 * {@code pointsPartiels}), que l'éditeur E3 affiche sous ce champ.
 */
public class BaremeInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "BAREME_INVALIDE";

    private BaremeInvalideException(String champ, String message) {
        super(champ, message);
    }

    /** Points maximum hors de [0, 2 000]. */
    public static BaremeInvalideException pointsMaxHorsBornes() {
        return new BaremeInvalideException("pointsMax", "Les points maximum vont de 0 à 2 000.");
    }

    /** Points partiels demandés pour une réponse libre, toujours notée en tout ou rien. */
    public static BaremeInvalideException pointsPartielsSansObjet() {
        return new BaremeInvalideException("pointsPartiels", "Pas de points partiels pour une réponse libre.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Écrans intermédiaires refusés (UC14) : écran en double, type inconnu, rang ou délai invalide, paramètres invalides,
 * question en double dans la requête. 422 {@code ECRANS_INVALIDES}, sur le chemin de la valeur fautive
 * ({@code ecransParQuestion[0].ecrans[1].delaiApresClotureSec} par exemple).
 */
public class EcransInvalidesException extends ExceptionDonneesInvalides {

    public static final String CODE = "ECRANS_INVALIDES";

    public EcransInvalidesException(String champ, String message) {
        super(champ, message);
    }

    /** La même erreur, le champ préfixé par la place de la question : {@code ecransParQuestion[2].} + champ. */
    public EcransInvalidesException sous(String prefixe) {
        return new EcransInvalidesException(prefixe + "." + champ(), getMessage());
    }

    @Override
    public String code() {
        return CODE;
    }
}

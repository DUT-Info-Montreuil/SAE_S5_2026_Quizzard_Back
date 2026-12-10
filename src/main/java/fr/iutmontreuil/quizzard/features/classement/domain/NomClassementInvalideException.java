package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/** Nom absent, vide ou de plus de 150 caractères : 422 {@code NOM_CLASSEMENT_INVALIDE}, sur le champ {@code nom}. */
public class NomClassementInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "NOM_CLASSEMENT_INVALIDE";

    public NomClassementInvalideException() {
        super("nom", "Le nom est obligatoire (" + Classement.NOM_MAX + " caractères au plus).");
    }

    @Override
    public String code() {
        return CODE;
    }
}

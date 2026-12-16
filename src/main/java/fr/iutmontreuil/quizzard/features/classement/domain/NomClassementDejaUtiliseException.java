package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * L'enseignant a déjà un classement de ce nom (majuscules et minuscules confondues) : 409
 * {@code NOM_CLASSEMENT_DEJA_UTILISE}. Le nom n'est pas recopié dans le message.
 */
public class NomClassementDejaUtiliseException extends ExceptionConflit {

    public static final String CODE = "NOM_CLASSEMENT_DEJA_UTILISE";

    public NomClassementDejaUtiliseException() {
        super("Vous avez déjà un classement de ce nom.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Classement inexistant ou d'un autre enseignant : 404 {@code CLASSEMENT_INTROUVABLE}, comme pour l'UC11. Un
 * classement d'un autre enseignant reçoit la même réponse, pour ne pas révéler son existence.
 */
public class ClassementIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "CLASSEMENT_INTROUVABLE";

    public ClassementIntrouvableException() {
        super("Classement introuvable.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

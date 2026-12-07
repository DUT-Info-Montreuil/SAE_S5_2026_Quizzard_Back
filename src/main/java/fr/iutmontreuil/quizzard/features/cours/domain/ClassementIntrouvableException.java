package fr.iutmontreuil.quizzard.features.cours.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Classement inexistant ou d'un autre enseignant : 404 {@code CLASSEMENT_INTROUVABLE} (UC11, tableau des cas
 * d'erreur). Un classement d'un autre enseignant reçoit la même réponse, pour ne pas révéler son existence.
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

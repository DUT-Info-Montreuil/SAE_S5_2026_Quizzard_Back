package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Image inexistante, d'un autre enseignant ou dont le fichier a été supprimé (UC4) : 404 {@code IMAGE_INTROUVABLE}.
 * Une image d'un autre enseignant reçoit la même réponse, pour ne pas révéler son existence.
 */
public class ImageIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "IMAGE_INTROUVABLE";

    public ImageIntrouvableException() {
        super("Image introuvable : ajoutez-la à nouveau.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/** L'image illustre déjà une autre question (UC4) : 409 {@code IMAGE_DEJA_RATTACHEE} ; une image par question. */
public class ImageDejaRattacheeException extends ExceptionConflit {

    public static final String CODE = "IMAGE_DEJA_RATTACHEE";

    public ImageDejaRattacheeException() {
        super("Cette image illustre déjà une autre question.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

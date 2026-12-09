package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionTropVolumineux;

/** Image de plus de 2 Mo (UC4) : 413 {@code IMAGE_TROP_VOLUMINEUSE}. */
public class ImageTropVolumineuseException extends ExceptionTropVolumineux {

    public static final String CODE = "IMAGE_TROP_VOLUMINEUSE";

    public ImageTropVolumineuseException() {
        super("L'image dépasse 2 Mo.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionTypeNonSupporte;

/**
 * Type réel du fichier, lu dans son en-tête et jamais dans son extension, autre que PNG, JPEG ou WebP (UC4) : 415
 * {@code IMAGE_TYPE_INVALIDE}. SVG et GIF sont refusés.
 */
public class ImageTypeInvalideException extends ExceptionTypeNonSupporte {

    public static final String CODE = "IMAGE_TYPE_INVALIDE";

    public ImageTypeInvalideException() {
        super("Formats acceptés : PNG, JPEG ou WebP.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

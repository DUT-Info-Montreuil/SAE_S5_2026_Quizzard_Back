package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Image vide, corrompue, sans dimensions, ou trop grande pour être décodée sans risque pour le serveur (UC4) : 422
 * {@code IMAGE_ILLISIBLE}, sur le champ {@code fichier}.
 */
public class ImageIllisibleException extends ExceptionDonneesInvalides {

    public static final String CODE = "IMAGE_ILLISIBLE";

    public ImageIllisibleException() {
        super("fichier", "L'image est illisible.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

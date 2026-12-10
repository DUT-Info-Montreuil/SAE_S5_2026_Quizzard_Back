package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Pas d'image à montrer : la question n'est pas la question ouverte de la séance, n'a pas d'image ou son fichier a
 * disparu (ticket 146). 404 {@code IMAGE_INTROUVABLE}, sans dire laquelle de ces raisons : l'image d'une question pas
 * encore ouverte ne doit pas se deviner.
 */
public class ImageQuestionIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "IMAGE_INTROUVABLE";

    public ImageQuestionIntrouvableException() {
        super("Image introuvable.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

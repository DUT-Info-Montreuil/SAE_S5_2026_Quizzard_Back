package fr.iutmontreuil.quizzard.shared.domain;

/**
 * Catégorie : le fichier reçu dépasse la taille permise par une règle métier (image de plus de 2 Mo…). Traduite en
 * 413.
 */
public abstract class ExceptionTropVolumineux extends ExceptionMetier {

    protected ExceptionTropVolumineux(String message) {
        super(message);
    }
}

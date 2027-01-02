package fr.iutmontreuil.quizzard.shared.domain;

/**
 * Catégorie : trop d'essais en peu de temps, l'opération est bloquée pour un moment. Traduite en 429.
 */
public abstract class ExceptionTropDeTentatives extends ExceptionMetier {

    protected ExceptionTropDeTentatives(String message) {
        super(message);
    }
}

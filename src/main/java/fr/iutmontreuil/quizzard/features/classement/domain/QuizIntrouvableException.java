package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Un quiz à relier n'existe pas ou appartient à un autre enseignant : 404 {@code QUIZ_INTROUVABLE} (« Liaison
 * refusée » du schéma de l'UC10). Rien n'est enregistré ; le quiz d'un autre enseignant n'est pas révélé.
 */
public class QuizIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "QUIZ_INTROUVABLE";

    public QuizIntrouvableException() {
        super("Quiz introuvable : seuls vos quiz peuvent être reliés.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

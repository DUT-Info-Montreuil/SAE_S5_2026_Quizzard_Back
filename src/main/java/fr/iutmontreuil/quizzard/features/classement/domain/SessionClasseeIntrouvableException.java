package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionIntrouvable;

/**
 * Rang de l'étudiant (UC12) demandé avec un code d'accès qui ne désigne aucune séance : 404
 * {@code SESSION_INTROUVABLE}, avec le message du cahier de l'UC12. Le code n'est pas recopié dans le message.
 */
public class SessionClasseeIntrouvableException extends ExceptionIntrouvable {

    public static final String CODE = "SESSION_INTROUVABLE";

    public SessionClasseeIntrouvableException() {
        super("Ce quiz n'existe pas ou est terminé.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

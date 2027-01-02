package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * Entrée non vérifiée avec un identifiant déjà présent dans la séance : 409 {@code DEJA_PRESENT} (UC15). Sans mot de
 * passe, connaître l'identifiant d'un camarade ne doit pas suffire pour prendre sa place.
 */
public class IdentifiantDejaPresentException extends ExceptionConflit {

    public IdentifiantDejaPresentException() {
        super("Cet identifiant participe déjà au quiz. Préviens ton enseignant.");
    }

    @Override
    public String code() {
        return "DEJA_PRESENT";
    }
}

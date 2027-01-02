package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * La dernière version du cours a des positions que l'enseignant n'a pas encore validées (UC6) : 409
 * {@code VERSION_A_VALIDER}. Aucun quiz du cours ne se lance avant.
 */
public class VersionAValiderException extends ExceptionConflit {

    public VersionAValiderException() {
        super("Validez d'abord la position des quiz dans la nouvelle version du cours.");
    }

    @Override
    public String code() {
        return "VERSION_A_VALIDER";
    }
}

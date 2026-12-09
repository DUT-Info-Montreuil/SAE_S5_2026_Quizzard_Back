package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * Réponse envoyée avant l'ouverture de la première question (séance {@code PREPAREE}) : 409
 * {@code SEANCE_NON_DEMARREE}. Distincte d'une séance terminée (QUIZZARD-87) : l'étudiant doit attendre, pas partir.
 */
public class SeanceNonDemarreeException extends ExceptionConflit {

    public static final String CODE = "SEANCE_NON_DEMARREE";

    public SeanceNonDemarreeException() {
        super("Le quiz n'a pas encore commencé : attends la première question.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

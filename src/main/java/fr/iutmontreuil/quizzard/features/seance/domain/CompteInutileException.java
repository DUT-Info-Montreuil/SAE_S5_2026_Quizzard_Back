package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/** Connexion, ou réglage de la connexion, sur un quiz qui n'est pas noté : 409 {@code QUIZ_NON_NOTE} (UC15). */
public class CompteInutileException extends ExceptionConflit {

    private CompteInutileException(String message) {
        super(message);
    }

    public static CompteInutileException pourEtudiant() {
        return new CompteInutileException("Ce quiz n'est pas noté : entre avec un pseudonyme.");
    }

    public static CompteInutileException pourEnseignant() {
        return new CompteInutileException("Ce quiz n'est pas noté : aucune connexion n'est demandée.");
    }

    @Override
    public String code() {
        return "QUIZ_NON_NOTE";
    }
}

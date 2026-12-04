package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/** La séance n'est pas clôturée : 409 {@code SEANCE_NON_TERMINEE} (UC16). */
public class SeanceNonTermineeException extends ExceptionConflit {

    public static final String CODE = "SEANCE_NON_TERMINEE";

    public SeanceNonTermineeException() {
        super("La correction se fait après la séance : clôturez-la d'abord.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

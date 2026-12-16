package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * La séance n'est pas clôturée : 409 {@code SEANCE_NON_TERMINEE}. Levée par la correction des réponses libres (UC16)
 * et par la consultation des résultats (UC17), chacune avec son message.
 */
public class SeanceNonTermineeException extends ExceptionConflit {

    public static final String CODE = "SEANCE_NON_TERMINEE";

    /** Correction des réponses libres (UC16). */
    public SeanceNonTermineeException() {
        this("La correction se fait après la séance : clôturez-la d'abord.");
    }

    private SeanceNonTermineeException(String message) {
        super(message);
    }

    /** Consultation des résultats (UC17) : ils se suivent en direct tant que la séance n'est pas terminée. */
    public static SeanceNonTermineeException pourConsultation() {
        return new SeanceNonTermineeException("Cette séance n'est pas encore terminée.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Passage automatique trop court (UC14) : il doit laisser au moins 3 s au dernier écran intermédiaire de chaque
 * question. 422 {@code DEROULE_INCOHERENT}, sur le champ {@code delaiPassageAutoSec}, avec le délai minimum.
 */
public class DerouleIncoherentException extends ExceptionDonneesInvalides {

    public static final String CODE = "DEROULE_INCOHERENT";

    private final int minimumSec;

    public DerouleIncoherentException(int minimumSec) {
        super("delaiPassageAutoSec",
                "Le passage automatique doit laisser 3 s au dernier écran (au moins " + minimumSec + " s).");
        this.minimumSec = minimumSec;
    }

    /** Plus petit délai de passage accepté avec les écrans actuels. */
    public int minimumSec() {
        return minimumSec;
    }

    @Override
    public String code() {
        return CODE;
    }
}

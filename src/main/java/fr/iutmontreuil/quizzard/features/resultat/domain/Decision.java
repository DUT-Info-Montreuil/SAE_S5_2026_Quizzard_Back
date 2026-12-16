package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;

/** Décision de l'enseignant sur un groupe de réponses libres identiques (UC16) : elle prime sur les motifs. */
public enum Decision {
    VALIDEE,
    REFUSEE;

    /** Statut de correction posé sur les réponses du groupe. */
    public StatutCorrection statut() {
        return this == VALIDEE ? StatutCorrection.VALIDEE : StatutCorrection.REFUSEE;
    }
}

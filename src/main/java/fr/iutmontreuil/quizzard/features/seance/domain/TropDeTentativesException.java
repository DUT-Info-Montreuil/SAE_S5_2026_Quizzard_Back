package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionTropDeTentatives;

/** Identifiant bloqué un moment dans la séance après trop d'échecs, qu'il existe ou non (429, UC15). */
public class TropDeTentativesException extends ExceptionTropDeTentatives {

    public TropDeTentativesException() {
        super("Trop d'essais : attends une minute avant de réessayer.");
    }

    @Override
    public String code() {
        return "TROP_DE_TENTATIVES";
    }
}

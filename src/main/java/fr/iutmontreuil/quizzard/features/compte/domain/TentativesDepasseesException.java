package fr.iutmontreuil.quizzard.features.compte.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionTropDeTentatives;

/** Identifiant bloqué après trop d'échecs, qu'il existe ou non (429). */
public class TentativesDepasseesException extends ExceptionTropDeTentatives {

    public TentativesDepasseesException() {
        super("Trop de tentatives de connexion. Réessayez dans quelques minutes.");
    }

    @Override
    public String code() {
        return "TENTATIVES_DEPASSEES";
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionTropDeTentatives;

/** Appareil qui a déjà créé le nombre maximum de participants dans la séance (429, UC8 et UC15). */
public class TropDEntreesException extends ExceptionTropDeTentatives {

    public TropDEntreesException() {
        super("Trop d'entrées dans ce quiz depuis cet appareil. Préviens ton enseignant.");
    }

    @Override
    public String code() {
        return "TROP_D_ENTREES";
    }
}

package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.Objects;

/**
 * Décision reçue pour un groupe (UC16).
 *
 * @param texteNormalise texte du groupe, tel que renvoyé par la lecture des groupes
 */
public record DecisionGroupe(String texteNormalise, Decision decision) {

    public DecisionGroupe {
        Objects.requireNonNull(texteNormalise);
        Objects.requireNonNull(decision);
    }

    /** Le texte est une réponse d'étudiant : il ne doit pas sortir dans les logs. */
    @Override
    public String toString() {
        return "DecisionGroupe[decision=" + decision + "]";
    }
}

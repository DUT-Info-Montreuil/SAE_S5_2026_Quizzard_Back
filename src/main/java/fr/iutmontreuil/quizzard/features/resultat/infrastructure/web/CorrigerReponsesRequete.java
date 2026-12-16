package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code PUT /api/sessions/{idSession}/questions/{idQuestion}/corrections} (UC16) : 1 à 300 décisions, une
 * seule par groupe. Une forme fautive donne 400 {@code REQUETE_INVALIDE}.
 */
record CorrigerReponsesRequete(
        @NotNull(message = "Les décisions sont obligatoires.")
        @Size(min = 1, max = 300, message = "De 1 à 300 décisions.")
        List<@Valid @NotNull(message = "Décision vide.") DecisionRequete> decisions) {

    /** Un même groupe ne reçoit qu'une décision par enregistrement. */
    @AssertTrue(message = "Un groupe ne reçoit qu'une décision.")
    boolean isSansDoublon() {
        if (decisions == null) {
            return true;
        }
        HashSet<String> textes = new HashSet<>();
        return decisions.stream().filter(Objects::nonNull).map(DecisionRequete::texteNormalise)
                .filter(Objects::nonNull).allMatch(textes::add);
    }
}

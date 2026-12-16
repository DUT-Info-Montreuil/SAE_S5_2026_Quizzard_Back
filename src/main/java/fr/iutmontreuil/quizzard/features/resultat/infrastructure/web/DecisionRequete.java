package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import fr.iutmontreuil.quizzard.features.resultat.domain.Decision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Décision sur un groupe. Une décision autre que {@code VALIDEE} ou {@code REFUSEE} rend le JSON illisible (400).
 *
 * @param texteNormalise texte du groupe, tel que renvoyé par la lecture des groupes
 */
record DecisionRequete(
        @NotBlank(message = "Le texte du groupe est obligatoire.")
        @Size(max = 1000, message = "Le texte du groupe fait 1 000 caractères au plus.") String texteNormalise,
        @NotNull(message = "La décision est obligatoire.") Decision decision) {

    /** Le texte est une réponse d'étudiant. */
    @Override
    public String toString() {
        return "DecisionRequete[decision=" + decision + "]";
    }
}

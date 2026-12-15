package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeInvalideException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/public/sessions/{codeAcces}/participants}. Le contrôle de forme évite un aller-retour
 * inutile ; le domaine ({@code Pseudonyme.de}) refait le contrôle après nettoyage et reste le dernier rempart.
 * Le motif tolère des espaces autour, que le domaine retire, mais exige au moins une lettre et rien d'autre que des
 * lettres et des chiffres ; ses quantificateurs possessifs le gardent linéaire.
 */
record RejoindreSessionRequest(
        @NotBlank(message = PseudonymeInvalideException.MESSAGE)
        @Size(min = 2, max = 20, message = PseudonymeInvalideException.MESSAGE)
        @Pattern(regexp = MOTIF_PSEUDONYME, message = PseudonymeInvalideException.MESSAGE)
        String pseudonyme) {

    static final String MOTIF_PSEUDONYME =
            "[\\p{Zs}\\s]*+(?=[\\p{M}\\p{Nd}]*+\\p{L})[\\p{L}\\p{M}\\p{Nd}]++[\\p{Zs}\\s]*+";
}

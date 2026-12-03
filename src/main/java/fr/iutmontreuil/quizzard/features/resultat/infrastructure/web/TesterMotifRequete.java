package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Corps de {@code POST /api/sessions/{idSession}/questions/{idQuestion}/motifs/test} (UC16). La longueur et la
 * syntaxe du motif sont des règles métier (422 {@code MOTIF_INVALIDE}).
 */
record TesterMotifRequete(
        @NotBlank(message = "Le motif est obligatoire.") String motif,
        @NotNull(message = "Le mode est obligatoire.") ModeMotif mode) {
}

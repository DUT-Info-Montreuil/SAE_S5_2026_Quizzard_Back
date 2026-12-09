package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/motifs/test} (UC4, élément 13 de E3). La longueur et la syntaxe du motif sont des règles
 * métier (422) ; l'exemple est borné par la validation (400).
 */
record TesterMotifExempleRequete(
        String motif,
        @NotNull(message = "Le mode du motif est obligatoire.") ModeMotif modeMotif,
        @NotNull(message = "L'exemple est obligatoire.")
        @Size(max = 1000, message = "L'exemple fait 1 000 caractères au plus.") String exemple) {
}

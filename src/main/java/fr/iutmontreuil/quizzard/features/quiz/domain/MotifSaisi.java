package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;

/** Motif accepté pour une réponse libre (UC4), avec son mode : SIMPLE ou REGEX (DESIGN.md §5). */
public record MotifSaisi(String motif, ModeMotif modeMotif) {
}

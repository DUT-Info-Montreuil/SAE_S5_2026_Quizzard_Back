package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import jakarta.validation.constraints.NotNull;

/**
 * Corps de {@code PUT /api/questions/{idQuestion}/bareme} (UC13). Un champ obligatoire absent, ou une valeur du
 * mauvais type, donne 400 ; les bornes sont des règles métier, contrôlées par le domaine (422).
 *
 * @param pointsMax         entier de 0 à 2 000
 * @param decroissanceTemps les points baissent-ils avec le temps de réponse ?
 * @param pointsPartiels    une réponse partiellement juste rapporte-t-elle une part des points ?
 * @param dureeSec          entier de 10 à 600, ou absent ({@code null}) pour la durée par défaut du quiz
 */
record ParametrerBaremeRequete(
        @NotNull(message = "Les points maximum sont obligatoires.") Integer pointsMax,
        @NotNull(message = "La décroissance avec le temps est obligatoire.") Boolean decroissanceTemps,
        @NotNull(message = "Les points partiels sont obligatoires.") Boolean pointsPartiels,
        Integer dureeSec) {
}

package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import jakarta.validation.constraints.NotNull;

/**
 * Corps de {@code PUT /api/quiz/{idQuiz}/duree} (UC5). Un champ absent, ou une valeur qui n'est pas un entier, donne
 * 400 ; les bornes sont une règle métier, contrôlée par le domaine (422).
 *
 * @param dureeParDefautSec entier de 10 à 600 : durée des questions qui n'ont pas la leur
 */
record DefinirDureeQuizRequete(
        @NotNull(message = "La durée par défaut est obligatoire.") Integer dureeParDefautSec) {
}

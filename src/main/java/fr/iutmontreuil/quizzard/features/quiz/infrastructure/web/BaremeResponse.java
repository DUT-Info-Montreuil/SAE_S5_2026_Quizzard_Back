package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

/**
 * Barème d'une question (UC13), lu ou enregistré : formulaire de E3 (éléments 8 et 12) et aperçu (élément 4).
 *
 * @param dureeSec           durée propre de la question, ou {@code null} si elle reprend celle du quiz
 * @param dureeEffectiveSec  durée appliquée en séance : celle de la question, sinon celle du quiz
 * @param pointsMinimumJuste points d'une réponse juste donnée à la dernière milliseconde
 * @param modifiable         faux si une séance du quiz est en cours : E3 grise « Enregistrer »
 */
record BaremeResponse(Long idQuestion, int pointsMax, boolean decroissanceTemps, boolean pointsPartiels,
                      Integer dureeSec, int dureeEffectiveSec, int pointsMinimumJuste, boolean modifiable) {
}

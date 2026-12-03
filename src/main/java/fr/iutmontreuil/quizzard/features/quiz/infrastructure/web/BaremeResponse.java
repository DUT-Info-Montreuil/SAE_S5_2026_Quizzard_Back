package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

/**
 * Barème enregistré (UC13), pour l'aperçu de E3 (élément 4).
 *
 * @param dureeSec           durée propre de la question, ou {@code null} si elle reprend celle du quiz
 * @param dureeEffectiveSec  durée appliquée en séance : celle de la question, sinon celle du quiz
 * @param pointsMinimumJuste points d'une réponse juste donnée à la dernière milliseconde
 */
record BaremeResponse(Long idQuestion, int pointsMax, boolean decroissanceTemps, boolean pointsPartiels,
                      Integer dureeSec, int dureeEffectiveSec, int pointsMinimumJuste) {
}

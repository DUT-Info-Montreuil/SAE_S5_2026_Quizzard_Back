package fr.iutmontreuil.quizzard.features.quiz.application.dto;

/**
 * Données du paramétrage d'un barème (UC13). L'enseignant vient de la session de connexion, jamais de la requête.
 *
 * @param dureeSec durée propre de la question, ou {@code null} pour la durée par défaut du quiz
 */
public record ParametrerBaremeDto(Long idQuestion, Long idEnseignant, int pointsMax, boolean decroissanceTemps,
                                  boolean pointsPartiels, Integer dureeSec) {
}

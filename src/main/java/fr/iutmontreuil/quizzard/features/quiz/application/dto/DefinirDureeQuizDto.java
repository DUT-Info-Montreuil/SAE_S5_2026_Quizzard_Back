package fr.iutmontreuil.quizzard.features.quiz.application.dto;

/**
 * Données de la définition de la durée d'un quiz (UC5). L'enseignant vient de la session de connexion, jamais de la
 * requête.
 *
 * @param dureeParDefautSec durée maximale de réponse des questions qui n'ont pas la leur, en secondes
 */
public record DefinirDureeQuizDto(Long idQuiz, Long idEnseignant, int dureeParDefautSec) {
}

package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.List;

/**
 * Résultats d'un participant de la séance (UC17, E10 élément 3).
 *
 * @param rang     1 pour le premier, selon la règle du classement de séance
 * @param identite seulement pour un quiz noté ; {@code null} sinon
 * @param points   points de chaque question, dans l'ordre des questions
 * @param total    score total enregistré
 */
public record ResultatParticipant(int rang, Long idParticipant, String pseudonyme, IdentiteEtudiant identite,
                                  boolean identiteVerifiee, List<PointsQuestion> points, int total) {

    public ResultatParticipant {
        points = List.copyOf(points);
    }

    /** @param points points finaux ; 0 si le participant n'a pas répondu */
    public record PointsQuestion(Long idQuestion, int points) {
    }
}

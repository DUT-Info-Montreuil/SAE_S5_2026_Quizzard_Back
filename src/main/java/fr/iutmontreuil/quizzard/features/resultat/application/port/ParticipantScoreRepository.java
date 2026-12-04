package fr.iutmontreuil.quizzard.features.resultat.application.port;

import java.util.List;

import fr.iutmontreuil.quizzard.features.resultat.application.dto.ScoreModifie;

/** Score total des participants d'une séance. */
public interface ParticipantScoreRepository {

    /**
     * Recalcule le score total de chaque participant de la séance comme la somme de ses points finaux, en une
     * requête.
     *
     * @return les participants dont le score a changé, avec l'ancien et le nouveau score
     */
    List<ScoreModifie> recalculerScores(Long idSession);
}

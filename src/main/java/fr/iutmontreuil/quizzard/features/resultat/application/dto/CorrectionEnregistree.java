package fr.iutmontreuil.quizzard.features.resultat.application.dto;

import java.util.List;

/**
 * Résultat de « Enregistrer et recalculer » (UC16).
 *
 * @param nbGroupesCorriges   groupes tranchés par cet enregistrement
 * @param nbReponsesModifiees réponses dont le statut ou les points finaux ont changé
 * @param resteAExaminer      réponses de la question encore à examiner
 * @param scoresModifies      participants dont le score total a changé
 */
public record CorrectionEnregistree(int nbGroupesCorriges, int nbReponsesModifiees, int resteAExaminer,
                                    List<ScoreModifie> scoresModifies) {

    public CorrectionEnregistree {
        scoresModifies = List.copyOf(scoresModifies);
    }
}

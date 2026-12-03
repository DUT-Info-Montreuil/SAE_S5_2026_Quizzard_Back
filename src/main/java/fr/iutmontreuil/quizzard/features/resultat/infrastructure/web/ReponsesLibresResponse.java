package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.resultat.domain.Decision;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;

/**
 * Vue de correction d'une question (UC16, E11) : énoncé et motifs en lecture seule, groupes de réponses identiques.
 *
 * @param resteAExaminer réponses encore à examiner : un quiz noté ne doit pas servir à l'évaluation avant zéro
 */
record ReponsesLibresResponse(Long idSession, Long idQuestion, String enonce, List<MotifResponse> motifs,
                              List<GroupeResponse> groupes, int resteAExaminer) {

    record MotifResponse(String motif, ModeMotif mode) {
    }

    /**
     * @param exemple  un texte tel que saisi par un étudiant
     * @param decision décision déjà enregistrée, ou {@code null}
     */
    record GroupeResponse(String texteNormalise, String exemple, int nbReponses, StatutCorrection statut,
                          Decision decision) {
    }
}

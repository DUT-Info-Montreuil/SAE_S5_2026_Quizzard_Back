package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.util.List;

/** Effet de « Enregistrer et recalculer » sur les scores (UC16, E11). Contient des pseudonymes : jamais en cache. */
record CorrectionResponse(Long idSession, Long idQuestion, int nbGroupesCorriges, int nbReponsesModifiees,
                          int resteAExaminer, List<ParticipantModifie> participantsModifies) {

    record ParticipantModifie(Long idParticipant, String pseudonyme, int ancienScore, int nouveauScore) {
    }
}

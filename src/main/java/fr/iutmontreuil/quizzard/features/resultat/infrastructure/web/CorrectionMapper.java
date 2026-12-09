package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrectionEnregistree;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.ReponsesLibresACorriger;

/** Conversion des résultats de l'UC16 en réponses JSON. */
final class CorrectionMapper {

    private CorrectionMapper() {
    }

    static CorrectionResponse versReponse(Long idSession, Long idQuestion, CorrectionEnregistree c) {
        return new CorrectionResponse(idSession, idQuestion, c.nbGroupesCorriges(), c.nbReponsesModifiees(),
                c.resteAExaminer(), c.scoresModifies().stream()
                .map(s -> new CorrectionResponse.ParticipantModifie(s.idParticipant(), s.pseudonyme(),
                        s.ancienScore(), s.nouveauScore()))
                .toList());
    }

    static ReponsesLibresResponse versReponse(ReponsesLibresACorriger r) {
        return new ReponsesLibresResponse(r.idSession(), r.question().idQuestion(), r.question().enonce(),
                r.question().motifs().stream()
                        .map(m -> new ReponsesLibresResponse.MotifResponse(m.motif(), m.mode()))
                        .toList(),
                r.groupes().stream()
                        .map(g -> new ReponsesLibresResponse.GroupeResponse(g.texteNormalise(), g.exemple(),
                                g.nbReponses(), g.statut(), g.decision()))
                        .toList(),
                r.resteAExaminer());
    }
}

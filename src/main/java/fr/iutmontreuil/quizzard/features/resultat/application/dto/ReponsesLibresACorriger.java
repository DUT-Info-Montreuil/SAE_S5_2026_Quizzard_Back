package fr.iutmontreuil.quizzard.features.resultat.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.resultat.domain.CorrectionQuestion;
import fr.iutmontreuil.quizzard.features.resultat.domain.GroupeReponses;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionACorriger;

/** Lecture des groupes de réponses d'une question à corriger (UC16, écran E11). */
public record ReponsesLibresACorriger(Long idSession, QuestionACorriger question, List<GroupeReponses> groupes,
                                      int resteAExaminer) {

    public static ReponsesLibresACorriger de(Long idSession, CorrectionQuestion correction) {
        return new ReponsesLibresACorriger(idSession, correction.question(), correction.groupes(),
                correction.resteAExaminer());
    }
}

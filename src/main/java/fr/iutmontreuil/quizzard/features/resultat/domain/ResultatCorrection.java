package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Effet des décisions sur une question (UC16) : les corrections à enregistrer et les réponses dont le statut ou les
 * points finaux ont changé.
 *
 * @param resteAExaminer réponses de la question encore à examiner après les décisions
 */
public record ResultatCorrection(List<Correction> corrections, List<ReponseACorriger> reponsesModifiees,
                                 int resteAExaminer) {

    public ResultatCorrection {
        corrections = List.copyOf(corrections);
        reponsesModifiees = List.copyOf(reponsesModifiees);
    }

    /** Relie chaque réponse modifiée à la correction enregistrée de son groupe. */
    public void lier(List<Correction> enregistrees) {
        Map<String, Long> parTexte = new HashMap<>();
        enregistrees.forEach(c -> parTexte.put(c.texteNormalise(), c.idCorrection()));
        reponsesModifiees.forEach(r -> r.lier(parTexte.get(r.texteNormalise())));
    }
}

package fr.iutmontreuil.quizzard.features.resultat.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.resultat.domain.DecisionGroupe;

/** Décisions de l'enseignant (UC16). L'enseignant vient de la session de connexion, jamais de la requête. */
public record CorrigerReponsesDto(Long idSession, Long idQuestion, Long idEnseignant, List<DecisionGroupe> decisions) {

    public CorrigerReponsesDto {
        decisions = List.copyOf(decisions);
    }
}

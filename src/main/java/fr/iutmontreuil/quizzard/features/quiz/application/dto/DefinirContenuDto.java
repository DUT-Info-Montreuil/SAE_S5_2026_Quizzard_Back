package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.domain.MotifSaisi;
import fr.iutmontreuil.quizzard.features.quiz.domain.PaireSaisie;
import fr.iutmontreuil.quizzard.features.quiz.domain.PropositionSaisie;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;

/**
 * Données de l'enregistrement du contenu d'une question (UC4). L'enseignant vient de la session de connexion, jamais
 * de la requête. Seule la liste du type est renseignée ; les autres sont vides.
 *
 * @param idImage image à rattacher, ou {@code null} pour retirer l'image
 */
public record DefinirContenuDto(Long idQuestion, Long idEnseignant, TypeQuestion type, String enonce,
                                List<PropositionSaisie> propositions, List<PaireSaisie> paires,
                                List<MotifSaisi> motifs, Long idImage) {

    public DefinirContenuDto {
        propositions = propositions == null ? List.of() : List.copyOf(propositions);
        paires = paires == null ? List.of() : List.copyOf(paires);
        motifs = motifs == null ? List.of() : List.copyOf(motifs);
    }
}

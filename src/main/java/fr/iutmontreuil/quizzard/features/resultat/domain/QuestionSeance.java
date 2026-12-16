package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.List;
import java.util.Objects;

import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/**
 * Question posée pendant une séance (copie figée {@code seance_question}), lue pour ses résultats (UC17).
 *
 * @param position     1 pour la première, dans l'ordre des pages de la version présentée
 * @param propositions propositions d'un QCM dans leur ordre d'affichage, vide pour les autres types
 * @param nbPaires     nombre de paires d'une question « points à relier », 0 pour les autres types
 */
public record QuestionSeance(Long idQuestion, int position, String enonce, TypeQuestion type,
                             List<PropositionSeance> propositions, int nbPaires) {

    public QuestionSeance {
        Objects.requireNonNull(idQuestion);
        Objects.requireNonNull(type);
        propositions = List.copyOf(propositions);
    }

    /**
     * Proposition d'un QCM, sans sa justesse : la répartition n'en a pas besoin.
     *
     * @param image image de la proposition (ticket 145), ou {@code null} ; le libellé est vide pour une image seule
     */
    public record PropositionSeance(Long idProposition, String libelle, ImageReponse image) {

        public PropositionSeance(Long idProposition, String libelle) {
            this(idProposition, libelle, null);
        }
    }
}

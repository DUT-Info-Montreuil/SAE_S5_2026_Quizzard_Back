package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Corps de {@code GET /api/public/sessions/{codeAcces}/etat}.
 *
 * @param question    question ouverte sans réponses attendues, ou {@code null}
 * @param dejaRepondu vrai si l'étudiant a déjà répondu à la question ouverte
 * @param scoreTotal         score de l'étudiant à la dernière clôture : sans les points de la question ouverte
 * @param rang               rang à la dernière clôture, absent avant la première clôture
 * @param nombreParticipants participants de la séance
 */
record EtatSeanceResponse(QuestionResponse question, boolean dejaRepondu, int scoreTotal,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Integer rang, int nombreParticipants) {

    /**
     * Question pour l'étudiant. Champs propres au type : {@code propositions} et {@code choixMultiple} (QCM),
     * {@code elementsGauche} et {@code elementsDroite} (points à relier) ; absents pour les autres types.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record QuestionResponse(
            Long idQuestion,
            int position,
            String type,
            String enonce,
            int dureeSec,
            OffsetDateTime echeance,
            List<PropositionResponse> propositions,
            Boolean choixMultiple,
            List<ElementResponse> elementsGauche,
            List<ElementResponse> elementsDroite,
            ImageResponse image) {
    }

    /**
     * Dimensions d'une image : le front lit celle de la question sur
     * {@code /api/public/sessions/{codeAcces}/questions/{idQuestion}/image}.
     */
    record ImageResponse(int largeur, int hauteur) {
    }

    /** @param image image de la proposition, ou absente ; {@code libelle} est vide pour une image seule */
    record PropositionResponse(Long idProposition, String libelle,
                               @JsonInclude(JsonInclude.Include.NON_NULL) ImageResponse image) {
    }

    /**
     * Élément à relier, désigné par l'identifiant de sa paire.
     *
     * @param image image de l'élément (ticket 145), ou absente ; {@code libelle} est vide pour une image seule
     */
    record ElementResponse(Long id, String libelle, @JsonInclude(JsonInclude.Include.NON_NULL) ImageResponse image) {
    }
}

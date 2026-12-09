package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Participant d'une séance, lu pour ses résultats (UC17).
 *
 * @param identite   prénom, nom et identifiant de l'annuaire, seulement pour un quiz noté ; {@code null} sinon
 * @param scoreTotal score enregistré, mis à jour par la correction des réponses libres (UC16)
 * @param dateEntree départage les ex aequo (ordre d'arrivée)
 */
public record ParticipantSeance(Long idParticipant, String pseudonyme, String identite, boolean identiteVerifiee,
                                int scoreTotal, LocalDateTime dateEntree) {

    public ParticipantSeance {
        Objects.requireNonNull(idParticipant);
        Objects.requireNonNull(dateEntree);
    }
}

package fr.iutmontreuil.quizzard.features.classement.application.dto;

import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/** Participant retrouvé par son jeton, avec sa séance et l'état de celle-ci. Ni pseudonyme ni jeton. */
public record ParticipantConnecte(Long idParticipant, Long idSession, EtatSession etatSession) {
}

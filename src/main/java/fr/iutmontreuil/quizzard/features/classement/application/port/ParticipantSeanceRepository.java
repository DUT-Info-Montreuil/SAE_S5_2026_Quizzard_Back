package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ParticipantConnecte;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/** Participant désigné par son jeton et état de sa séance, lus par la feature {@code classement} (aucune écriture). */
public interface ParticipantSeanceRepository {

    /**
     * Participant dont l'empreinte du jeton correspond, dans la séance de ce code d'accès.
     *
     * @return vide si le jeton est inconnu, remplacé ou d'une autre séance
     */
    Optional<ParticipantConnecte> trouverParJeton(String codeAcces, String empreinteJeton);

    /** Vrai si une séance porte ce code d'accès, quel que soit son état. */
    boolean existeSeance(String codeAcces);

    /** État de la séance, ou vide si elle n'existe pas. */
    Optional<EtatSession> etat(Long idSession);
}

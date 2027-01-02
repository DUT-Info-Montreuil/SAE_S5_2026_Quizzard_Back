package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.time.Duration;
import java.util.UUID;

import fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException;

/**
 * Limite le nombre de participants créés par un même appareil dans une séance (QUIZZARD-81). L'appareil est reconnu par
 * un identifiant aléatoire gardé dans un cookie, jamais par l'adresse IP : une salle entière peut partager la même.
 */
public interface LimiteurEntrees {

    /** Durée pendant laquelle un appareil est reconnu après sa dernière entrée : bien plus longue qu'une séance. */
    Duration CONSERVATION = Duration.ofHours(24);

    /**
     * Compte une entrée, à appeler dans la transaction qui crée le participant : si elle est annulée (pseudonyme pris,
     * par exemple), l'entrée ne compte pas.
     *
     * @throws TropDEntreesException si l'appareil a déjà atteint la limite dans cette séance
     */
    void compter(Long idSession, UUID appareil);
}

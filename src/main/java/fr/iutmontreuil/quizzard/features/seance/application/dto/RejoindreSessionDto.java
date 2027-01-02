package fr.iutmontreuil.quizzard.features.seance.application.dto;

import java.util.UUID;

/**
 * Commande « rejoindre une séance » : le code d'accès (lu dans l'adresse), le pseudonyme saisi, tel quel, avant
 * nettoyage, et l'appareil d'où vient la demande (identifiant du cookie, QUIZZARD-81).
 * {@link #toString()} ne montre rien : ni le pseudonyme (donnée personnelle) ni le code d'accès
 * (secret du lien) ne doivent passer dans un log.
 */
public record RejoindreSessionDto(String codeAcces, String pseudonyme, UUID appareil) {

    @Override
    public String toString() {
        return "RejoindreSessionDto[masqué]";
    }
}

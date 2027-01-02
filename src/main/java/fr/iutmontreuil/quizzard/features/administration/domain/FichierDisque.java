package fr.iutmontreuil.quizzard.features.administration.domain;

import java.time.Instant;

/**
 * Fichier trouvé dans le dossier de stockage.
 *
 * @param chemin relatif au dossier de stockage, avec des {@code /}, comme {@code chemin_stockage} en base
 */
public record FichierDisque(String chemin, long tailleOctets, Instant dateModification) {
}

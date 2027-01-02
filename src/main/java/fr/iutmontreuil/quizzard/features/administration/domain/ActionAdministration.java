package fr.iutmontreuil.quizzard.features.administration.domain;

import java.time.Instant;

/**
 * Ligne du journal d'administration.
 *
 * @param nom           contenu ou fichier concerné, {@code null} pour une consultation
 * @param espaceLibere  octets libérés, {@code null} si l'action n'en libère pas
 * @param nombreSeances séances conservées par un archivage, sinon {@code null}
 */
public record ActionAdministration(Instant date, TypeAction action, String nom, Long espaceLibere,
                                   Integer nombreSeances) {
}

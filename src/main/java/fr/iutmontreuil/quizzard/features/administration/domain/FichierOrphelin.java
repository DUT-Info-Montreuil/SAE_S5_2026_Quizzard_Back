package fr.iutmontreuil.quizzard.features.administration.domain;

import java.time.Instant;

/**
 * Fichier qui ne sert plus à aucun cours ni quiz.
 *
 * @param idFichier opaque pour le front : {@code f-} et le chemin relatif en Base64url, ou {@code i-} et l'identifiant
 *                  d'une image sans question
 * @param nom       nom sur le disque, tiré au hasard ; jamais le nom d'origine donné par l'enseignant
 */
public record FichierOrphelin(String idFichier, String nom, long tailleOctets, Instant date) {
}

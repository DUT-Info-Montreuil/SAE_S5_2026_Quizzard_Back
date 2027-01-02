package fr.iutmontreuil.quizzard.features.administration.domain;

import java.time.Instant;

/** Image enregistrée qu'aucune question, proposition ni paire n'utilise, et dont le fichier n'a pas été supprimé. */
public record ImageLibre(Long idImage, String chemin, long tailleOctets, Instant dateAjout) {
}

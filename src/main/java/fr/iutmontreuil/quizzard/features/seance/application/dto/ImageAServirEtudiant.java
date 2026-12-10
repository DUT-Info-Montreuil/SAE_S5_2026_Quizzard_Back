package fr.iutmontreuil.quizzard.features.seance.application.dto;

import java.nio.file.Path;

/** Fichier de l'image d'une question à renvoyer pendant la séance, avec son type réel. */
public record ImageAServirEtudiant(Path fichier, String typeMime) {
}

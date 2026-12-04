package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.nio.file.Path;

/** Fichier d'une image à renvoyer à son enseignant (aperçu de E3), avec son type réel. */
public record ImageAServir(Path fichier, String typeMime) {
}

package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.io.InputStream;

/**
 * Données du téléversement d'une image (UC4). L'enseignant vient de la session de connexion, jamais de la requête.
 *
 * @param nomFichier nom d'origine donné par le navigateur : gardé, jamais utilisé comme chemin ni journalisé
 */
public record TeleverserImageDto(InputStream contenu, String nomFichier, Long idEnseignant) {
}

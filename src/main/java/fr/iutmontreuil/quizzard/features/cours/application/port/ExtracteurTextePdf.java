package fr.iutmontreuil.quizzard.features.cours.application.port;

import java.nio.file.Path;
import java.util.List;

/** Lecture du texte d'un PDF, pour retrouver la position des pages insérées dans une nouvelle version (UC6). */
public interface ExtracteurTextePdf {

    /**
     * @return un texte par page, vide pour une page sans texte ; liste vide si le fichier ne peut pas être lu (l'échec
     *         est journalisé, sans citer le fichier)
     */
    List<String> textesDesPages(Path chemin);
}

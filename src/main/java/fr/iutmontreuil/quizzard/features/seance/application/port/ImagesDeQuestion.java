package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion;

/** Images qui illustrent une question jouée en séance et ses réponses (tickets 145 et 146). */
public interface ImagesDeQuestion {

    /** Côté d'un élément à relier. */
    enum Cote { GAUCHE, DROITE }

    /** Vide si la question n'a pas d'image, ou si son fichier a été supprimé. */
    Optional<ImageDeQuestion> trouver(Long idQuestion);

    /** Vide si la proposition n'appartient pas à cette question, n'a pas d'image, ou si son fichier a été supprimé. */
    Optional<ImageDeQuestion> trouverPourProposition(Long idQuestion, Long idProposition);

    /** Vide si la paire n'appartient pas à cette question, si l'élément n'a pas d'image ou si son fichier a disparu. */
    Optional<ImageDeQuestion> trouverPourElement(Long idQuestion, Long idPaire, Cote cote);

    /**
     * Dimensions des images de la question et de ses réponses, pour les annoncer avec la question ; une image dont le
     * fichier a été supprimé est ignorée.
     */
    ImagesQuestion dimensions(Long idQuestion);
}

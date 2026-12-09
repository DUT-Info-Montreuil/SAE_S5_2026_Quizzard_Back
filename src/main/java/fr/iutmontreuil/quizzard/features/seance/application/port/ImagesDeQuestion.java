package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;

/** Image qui illustre une question jouée en séance (ticket 146). */
public interface ImagesDeQuestion {

    /** Vide si la question n'a pas d'image, ou si son fichier a été supprimé. */
    Optional<ImageDeQuestion> trouver(Long idQuestion);
}

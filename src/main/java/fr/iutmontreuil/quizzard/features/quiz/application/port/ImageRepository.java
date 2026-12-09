package fr.iutmontreuil.quizzard.features.quiz.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.quiz.domain.Image;

/** Images des questions (UC4). */
public interface ImageRepository {

    /**
     * Image de l'enseignant dont le fichier n'a pas été supprimé, avec la question qu'elle illustre (ou aucune).
     *
     * @return vide si l'image n'existe pas, appartient à un autre enseignant ou si son fichier a été supprimé
     */
    Optional<Image> trouverPourRattachement(Long idImage, Long idEnseignant);

    /** Enregistre une nouvelle image, sans question, et la renvoie avec son identifiant. */
    Image enregistrer(Image image);
}

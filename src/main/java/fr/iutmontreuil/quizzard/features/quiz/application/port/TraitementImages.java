package fr.iutmontreuil.quizzard.features.quiz.application.port;

import fr.iutmontreuil.quizzard.features.cours.application.dto.FichierTemporaire;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ImagePreparee;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageIllisibleException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageTypeInvalideException;

/** Contrôle et préparation d'une image téléversée (UC4), sans dépendre d'une bibliothèque dans l'application. */
public interface TraitementImages {

    /**
     * Lit l'en-tête du fichier pour en déduire le type réel (PNG, JPEG ou WebP), décode l'image et la réduit à 1 920
     * px de large au plus en gardant ses proportions.
     *
     * @return le fichier à ranger : le fichier reçu s'il n'a pas été réduit, sinon un nouveau fichier temporaire
     * @throws ImageTypeInvalideException type réel autre que PNG, JPEG ou WebP
     * @throws ImageIllisibleException    fichier corrompu, sans dimensions, ou trop grand pour être décodé
     */
    ImagePreparee preparer(FichierTemporaire fichier);
}

package fr.iutmontreuil.quizzard.features.quiz.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.port.LectureFichiersCours;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ImageAServir;
import fr.iutmontreuil.quizzard.features.quiz.application.port.ImageRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageIntrouvableException;

/**
 * UC4, aperçu de E3 : le fichier d'une image, renvoyé à son enseignant seulement. Pendant la séance, l'image est
 * servie aux étudiants par le canal de la séance, hors de ce cas.
 */
@Service
public class LireImageUseCase {

    private final ImageRepository images;
    private final LectureFichiersCours fichiers;

    public LireImageUseCase(ImageRepository images, LectureFichiersCours fichiers) {
        this.images = images;
        this.fichiers = fichiers;
    }

    /**
     * @throws ImageIntrouvableException image inexistante, d'un autre enseignant, ou dont le fichier a disparu (404)
     */
    @Transactional(readOnly = true)
    public ImageAServir executer(Long idImage, Long idEnseignant) {
        Image image = images.trouverPourRattachement(idImage, idEnseignant)
                .orElseThrow(ImageIntrouvableException::new);
        return fichiers.fichierLisible(image.cheminStockage())
                .map(fichier -> new ImageAServir(fichier, image.typeMime()))
                .orElseThrow(ImageIntrouvableException::new);
    }
}

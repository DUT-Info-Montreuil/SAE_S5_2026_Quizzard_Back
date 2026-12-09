package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.port.LectureFichiersCours;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageAServirEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.SessionQuizRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.ImageQuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;

/**
 * Ticket 146 : sert l'image de la question ouverte et celles de ses propositions aux étudiants (téléphones) et à l'écran projeté. L'image n'est
 * servie que pour la question de la position courante d'une séance en cours : celle d'une question à venir ne sort
 * pas du serveur. Le code d'accès suffit, sans jeton de participant : une balise {@code <img>} ne peut pas envoyer
 * d'en-tête, et l'écran projeté n'a pas de jeton ; le code est déjà ce qui donne accès à la séance (lien et QR code).
 */
@Service
public class ServirImageQuestionUseCase {

    private final SessionQuizRepository sessions;
    private final ImagesDeQuestion images;
    private final LectureFichiersCours fichiers;

    public ServirImageQuestionUseCase(SessionQuizRepository sessions, ImagesDeQuestion images,
                                      LectureFichiersCours fichiers) {
        this.sessions = sessions;
        this.images = images;
        this.fichiers = fichiers;
    }

    /**
     * @throws SessionIntrouvableException        aucune séance ne porte ce code (404)
     * @throws ImageQuestionIntrouvableException  question pas ouverte, sans image ou fichier disparu (404)
     */
    @Transactional(readOnly = true)
    public ImageAServirEtudiant executer(String codeAcces, Long idQuestion) {
        verifierQuestionOuverte(codeAcces, idQuestion);
        return servir(images.trouver(idQuestion));
    }

    /**
     * Image d'une proposition de QCM (ticket 145), avec les mêmes règles que l'image de la question.
     *
     * @throws SessionIntrouvableException        aucune séance ne porte ce code (404)
     * @throws ImageQuestionIntrouvableException  question pas ouverte, proposition d'une autre question, sans image
     *                                            ou fichier disparu (404)
     */
    @Transactional(readOnly = true)
    public ImageAServirEtudiant executer(String codeAcces, Long idQuestion, Long idProposition) {
        verifierQuestionOuverte(codeAcces, idQuestion);
        return servir(images.trouverPourProposition(idQuestion, idProposition));
    }

    private void verifierQuestionOuverte(String codeAcces, Long idQuestion) {
        SessionQuiz session = sessions.trouverParCodeAcces(codeAcces).orElseThrow(SessionIntrouvableException::new);
        if (session.etat() != EtatSession.EN_COURS || !idQuestion.equals(session.idQuestionOuverte())) {
            throw new ImageQuestionIntrouvableException();
        }
    }

    private ImageAServirEtudiant servir(Optional<ImageDeQuestion> image) {
        return image
                .flatMap(i -> fichiers.fichierLisible(i.cheminStockage())
                        .map(fichier -> new ImageAServirEtudiant(fichier, i.typeMime())))
                .orElseThrow(ImageQuestionIntrouvableException::new);
    }
}

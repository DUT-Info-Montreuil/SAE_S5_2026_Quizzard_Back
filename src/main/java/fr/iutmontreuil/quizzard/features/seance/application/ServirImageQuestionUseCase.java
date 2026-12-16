package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.port.LectureFichiersCours;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageAServirEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.GrainesDeMelange;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion.Cote;
import fr.iutmontreuil.quizzard.features.seance.application.port.QuestionRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.SessionQuizRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.Paire;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionPointsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.ImageQuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;

/**
 * Ticket 146 : sert l'image de la question ouverte et celles de ses réponses (propositions, éléments à relier) aux
 * étudiants (téléphones) et à l'écran projeté. L'image n'est servie que pour la question de la position courante
 * d'une séance en cours : celle d'une question à venir ne sort pas du serveur. Le code d'accès suffit, sans jeton de participant : une balise {@code <img>} ne peut pas envoyer
 * d'en-tête, et l'écran projeté n'a pas de jeton ; le code est déjà ce qui donne accès à la séance (lien et QR code).
 */
@Service
public class ServirImageQuestionUseCase {

    private final SessionQuizRepository sessions;
    private final QuestionRepository questions;
    private final ImagesDeQuestion images;
    private final GrainesDeMelange graines;
    private final LectureFichiersCours fichiers;

    public ServirImageQuestionUseCase(SessionQuizRepository sessions, QuestionRepository questions,
                                      ImagesDeQuestion images, GrainesDeMelange graines,
                                      LectureFichiersCours fichiers) {
        this.sessions = sessions;
        this.questions = questions;
        this.images = images;
        this.graines = graines;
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

    /**
     * Image d'un élément à relier (ticket 145), avec les mêmes règles que l'image de la question. L'élément est
     * désigné comme dans la question envoyée aux étudiants, par sa place dans sa colonne : l'adresse ne révèle pas
     * sa paire.
     *
     * @throws SessionIntrouvableException        aucune séance ne porte ce code (404)
     * @throws ImageQuestionIntrouvableException  question pas ouverte, élément inconnu, élément sans image ou
     *                                            fichier disparu (404)
     */
    @Transactional(readOnly = true)
    public ImageAServirEtudiant executer(String codeAcces, Long idQuestion, Long idElement, Cote cote) {
        SessionQuiz session = verifierQuestionOuverte(codeAcces, idQuestion);
        QuestionPointsARelier relier = questions.trouverPourSeance(session.idSession(), idQuestion)
                .filter(QuestionPointsARelier.class::isInstance)
                .map(QuestionPointsARelier.class::cast)
                .orElseThrow(ImageQuestionIntrouvableException::new);
        ElementsARelier elements = ElementsARelier.melanger(relier.paires().stream().map(Paire::idPaire).toList(),
                graines.graine(session.idSession(), idQuestion));
        Long idPaire = cote == Cote.GAUCHE ? elements.paireGauche(idElement) : elements.paireDroite(idElement);
        if (idPaire == null) {
            throw new ImageQuestionIntrouvableException();
        }
        return servir(images.trouverPourElement(idQuestion, idPaire, cote));
    }

    private SessionQuiz verifierQuestionOuverte(String codeAcces, Long idQuestion) {
        SessionQuiz session = sessions.trouverParCodeAcces(codeAcces).orElseThrow(SessionIntrouvableException::new);
        if (session.etat() != EtatSession.EN_COURS || !idQuestion.equals(session.idQuestionOuverte())) {
            throw new ImageQuestionIntrouvableException();
        }
        return session;
    }

    private ImageAServirEtudiant servir(Optional<ImageDeQuestion> image) {
        return image
                .flatMap(i -> fichiers.fichierLisible(i.cheminStockage())
                        .map(fichier -> new ImageAServirEtudiant(fichier, i.typeMime())))
                .orElseThrow(ImageQuestionIntrouvableException::new);
    }
}

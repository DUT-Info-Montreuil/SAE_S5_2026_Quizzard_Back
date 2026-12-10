package fr.iutmontreuil.quizzard.features.seance.application;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.seance.application.dto.CorrectionQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.DeroulementSeance;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QrCode;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionProjetee;
import fr.iutmontreuil.quizzard.features.seance.application.dto.RepartitionReponses;
import fr.iutmontreuil.quizzard.features.seance.application.port.GenerateurQrCode;
import fr.iutmontreuil.quizzard.features.seance.application.port.GrainesDeMelange;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.LiensAcces;
import fr.iutmontreuil.quizzard.features.seance.application.port.MinuterieSeance;
import fr.iutmontreuil.quizzard.features.seance.application.port.SuiviSeanceRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.Quiz;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceAnimee;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/** Construit l'état d'une séance pour l'écran E5, dans la transaction du cas d'usage appelant. */
@Component
class VueEnseignant {

    private final SuiviSeanceRepository suivi;
    private final LiensAcces liens;
    private final GenerateurQrCode generateurQrCode;
    private final MinuterieSeance minuterie;
    private final ImagesDeQuestion images;
    private final GrainesDeMelange graines;
    private final Clock horloge;

    VueEnseignant(SuiviSeanceRepository suivi, LiensAcces liens, GenerateurQrCode generateurQrCode,
                  MinuterieSeance minuterie, ImagesDeQuestion images, GrainesDeMelange graines, Clock horloge) {
        this.suivi = suivi;
        this.liens = liens;
        this.generateurQrCode = generateurQrCode;
        this.images = images;
        this.graines = graines;
        this.minuterie = minuterie;
        this.horloge = horloge;
    }

    /**
     * Question projetée et annoncée aux étudiants, avec les dimensions de ses images (tickets 145 et 146) et ses
     * colonnes à relier mélangées avec la graine secrète de la séance.
     */
    QuestionProjetee projeter(Long idSession, QuestionDeSeance question, int position, LocalDateTime echeance) {
        return QuestionProjetee.de(question, position, echeance, images.dimensions(question.idQuestion()),
                graine(idSession, question));
    }

    /** Correction de la question close, avec les identifiants d'éléments que les étudiants ont vus. */
    CorrectionQuestion corriger(Long idSession, QuestionDeSeance question, int position,
                                RepartitionReponses reponses) {
        return CorrectionQuestion.de(question, position, reponses, graine(idSession, question));
    }

    /** Seules les questions « points à relier » ont des colonnes à mélanger. */
    private long graine(Long idSession, QuestionDeSeance question) {
        return question.type() == TypeQuestion.POINTS_A_RELIER ? graines.graine(idSession, question.idQuestion())
                : 0;
    }

    DeroulementSeance decrire(SeanceAnimee seance, Quiz quiz) {
        String lien = null;
        QrCode qrCode = null;
        if (!seance.estTerminee()) {
            lien = liens.lienAcces(seance.jeton());
            qrCode = generateurQrCode.generer(lien);
        }
        QuestionProjetee projetee = null;
        Long tempsRestantMs = null;
        RepartitionReponses reponses = null;
        CorrectionQuestion correction = null;
        LocalDateTime prochainPassage = null;
        Optional<QuestionDeSeance> courante = quiz.question(seance.positionCourante());
        if (courante.isPresent()) {
            QuestionDeSeance question = courante.get();
            int position = seance.positionCourante();
            projetee = projeter(seance.idSession(), question, position, seance.echeanceQuestion());
            reponses = suivi.repartition(seance.idSession(), question.idQuestion());
            if (seance.aUneQuestionOuverte()) {
                tempsRestantMs = Math.max(0,
                        Duration.between(LocalDateTime.now(horloge), seance.echeanceQuestion()).toMillis());
            } else {
                correction = corriger(seance.idSession(), question, position, reponses);
                if (!seance.estTerminee()) {
                    prochainPassage = minuterie.prochainPassage(seance.idSession(), position).orElse(null);
                }
            }
        }
        return new DeroulementSeance(seance, quiz.titre(), quiz.nbQuestions(), lien, qrCode,
                suivi.compterConnectes(seance.idSession()), projetee, tempsRestantMs, reponses, correction,
                prochainPassage);
    }
}

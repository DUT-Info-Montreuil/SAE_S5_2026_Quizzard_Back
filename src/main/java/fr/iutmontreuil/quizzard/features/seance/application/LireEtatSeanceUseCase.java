package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.seance.application.IdentificationParticipant.ParticipantEnSeance;
import fr.iutmontreuil.quizzard.features.seance.application.dto.EtatSeanceEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionPourEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionPourEtudiant.Choix;
import fr.iutmontreuil.quizzard.features.seance.application.port.GrainesDeMelange;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.QuestionRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.ReponseRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.SuiviSeanceRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.Paire;
import fr.iutmontreuil.quizzard.features.seance.domain.Proposition;
import fr.iutmontreuil.quizzard.features.seance.domain.Question;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionPointsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionQcm;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionReponseLibre;
import fr.iutmontreuil.quizzard.features.seance.domain.ScoreParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;

/**
 * État de la séance pour un étudiant (écran E8, au chargement et après une reconnexion) : la question ouverte sans
 * ses réponses attendues, si l'étudiant y a déjà répondu, et son score et son rang à la dernière clôture.
 */
@Service
public class LireEtatSeanceUseCase {

    private final IdentificationParticipant identification;
    private final QuestionRepository questions;
    private final ReponseRepository reponses;
    private final SuiviSeanceRepository suivi;
    private final ImagesDeQuestion images;
    private final GrainesDeMelange graines;

    public LireEtatSeanceUseCase(IdentificationParticipant identification, QuestionRepository questions,
                                 ReponseRepository reponses, SuiviSeanceRepository suivi, ImagesDeQuestion images,
                                 GrainesDeMelange graines) {
        this.identification = identification;
        this.questions = questions;
        this.reponses = reponses;
        this.suivi = suivi;
        this.images = images;
        this.graines = graines;
    }

    /** Seules les questions « points à relier » ont des colonnes à mélanger. */
    static long graine(GrainesDeMelange graines, Long idSession, Question question) {
        return question instanceof QuestionPointsARelier ? graines.graine(idSession, question.idQuestion()) : 0;
    }

    @Transactional(readOnly = true)
    public EtatSeanceEtudiant executer(String codeAcces, String jeton) {
        ParticipantEnSeance acces = identification.identifier(codeAcces, jeton);
        SessionQuiz session = acces.session();
        Long idParticipant = acces.participant().idParticipant();
        Classement classement = classement(session, idParticipant, acces.participant().scoreTotal());
        if (!session.aUneQuestionOuverte()) {
            return classement.etat(null, false);
        }
        return questions.trouverPourSeance(session.idSession(), session.idQuestionOuverte())
                .map(q -> classement.etat(pourEtudiant(q, session, images.dimensions(q.idQuestion()),
                                graine(graines, session.idSession(), q)),
                        reponses.existePour(idParticipant, q.idQuestion())))
                .orElseGet(() -> classement.etat(null, false));
    }

    /** Score et rang de l'étudiant à la dernière clôture, et nombre de participants. */
    private record Classement(int score, Integer rang, int nombreParticipants) {

        EtatSeanceEtudiant etat(QuestionPourEtudiant question, boolean dejaRepondu) {
            return new EtatSeanceEtudiant(question, dejaRepondu, score, rang, nombreParticipants);
        }
    }

    /**
     * Pendant une question ouverte, ses points ne comptent pas encore (QUIZZARD-84) : sinon le score qui monte juste
     * après la réponse dirait si elle est juste. Pas de rang avant la première clôture.
     */
    private Classement classement(SessionQuiz session, Long idParticipant, int scoreEnregistre) {
        boolean questionOuverte = session.aUneQuestionOuverte();
        List<ScoreParticipant> scores = suivi.scores(session.idSession(), session.idQuestionOuverte());
        boolean aucuneCloture = session.positionCourante() == 0 || session.positionCourante() == 1 && questionOuverte;
        Map<Long, Integer> rangs = aucuneCloture ? Map.of()
                : ClassementDeSeance.rangsALaDerniereCloture(scores, questionOuverte);
        int score = scores.stream()
                .filter(s -> s.idParticipant().equals(idParticipant))
                .findFirst()
                .map(s -> ClassementDeSeance.scoreALaDerniereCloture(s, questionOuverte))
                .orElse(questionOuverte ? 0 : scoreEnregistre);
        return new Classement(score, rangs.get(idParticipant), scores.size());
    }

    /**
     * Vue sans réponses attendues : seuls l'énoncé, les libellés et les dimensions des images (tickets 145 et 146)
     * sortent du serveur.
     *
     * @param graine graine secrète du mélange des colonnes à relier ({@link GrainesDeMelange})
     */
    public static QuestionPourEtudiant pourEtudiant(Question question, SessionQuiz session, ImagesQuestion images,
                                                    long graine) {
        List<Choix> propositions = List.of();
        boolean choixMultiple = false;
        List<Choix> gauche = List.of();
        List<Choix> droite = List.of();
        switch (question) {
            case QuestionQcm qcm -> {
                propositions = qcm.propositions().stream()
                        .sorted(Comparator.comparingInt(Proposition::rang))
                        .map(p -> new Choix(p.idProposition(), p.libelle(), images.proposition(p.idProposition())))
                        .toList();
                choixMultiple = qcm.choixMultiple();
            }
            case QuestionPointsARelier relier -> {
                // Même mélange que la question projetée : graine secrète de la séance, éléments désignés par leur
                // place dans leur colonne. L'écran ne change pas pendant que l'étudiant relie.
                Map<Long, Paire> paires = relier.paires().stream()
                        .collect(Collectors.toMap(Paire::idPaire, Function.identity()));
                ElementsARelier elements = ElementsARelier.melanger(paires.keySet(), graine);
                gauche = elements.ordreGauche().stream()
                        .map(id -> new Choix(elements.idGauche(id), paires.get(id).elementGauche(),
                                images.elementGauche(id)))
                        .toList();
                droite = elements.ordreDroite().stream()
                        .map(id -> new Choix(elements.idDroite(id), paires.get(id).elementDroit(),
                                images.elementDroite(id)))
                        .toList();
            }
            case QuestionReponseLibre _ -> {
                // Ni motif ni réponse attendue : l'énoncé suffit.
            }
        }
        return new QuestionPourEtudiant(question.idQuestion(), session.positionCourante(), question.type(),
                question.enonce(), question.dureeSec(), session.echeanceQuestion(), propositions, choixMultiple,
                gauche, droite, images.question());
    }
}

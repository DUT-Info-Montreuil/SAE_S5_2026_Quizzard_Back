package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.seance.application.IdentificationParticipant.ParticipantEnSeance;
import fr.iutmontreuil.quizzard.features.seance.application.dto.EtatSeanceEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionPourEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionPourEtudiant.Choix;
import fr.iutmontreuil.quizzard.features.seance.application.port.QuestionRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.ReponseRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.SuiviSeanceRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance;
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

    public LireEtatSeanceUseCase(IdentificationParticipant identification, QuestionRepository questions,
                                 ReponseRepository reponses, SuiviSeanceRepository suivi) {
        this.identification = identification;
        this.questions = questions;
        this.reponses = reponses;
        this.suivi = suivi;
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
                .map(q -> classement.etat(pourEtudiant(q, session), reponses.existePour(idParticipant, q.idQuestion())))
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

    /** Vue sans réponses attendues : seuls l'énoncé et les libellés sortent du serveur. */
    public static QuestionPourEtudiant pourEtudiant(Question question, SessionQuiz session) {
        List<Choix> propositions = List.of();
        boolean choixMultiple = false;
        List<Choix> gauche = List.of();
        List<Choix> droite = List.of();
        switch (question) {
            case QuestionQcm qcm -> {
                propositions = qcm.propositions().stream()
                        .sorted(Comparator.comparingInt(Proposition::rang))
                        .map(p -> new Choix(p.idProposition(), p.libelle()))
                        .toList();
                choixMultiple = qcm.choixMultiple();
            }
            case QuestionPointsARelier relier -> {
                gauche = melanger(relier.paires().stream()
                        .map(p -> new Choix(p.idPaire(), p.elementGauche())).toList(), relier.idQuestion());
                droite = melanger(relier.paires().stream()
                        .map(p -> new Choix(p.idPaire(), p.elementDroit())).toList(), ~relier.idQuestion());
            }
            case QuestionReponseLibre _ -> {
                // Ni motif ni réponse attendue : l'énoncé suffit.
            }
        }
        return new QuestionPourEtudiant(question.idQuestion(), session.positionCourante(), question.type(),
                question.enonce(), question.dureeSec(), session.echeanceQuestion(), propositions, choixMultiple,
                gauche, droite);
    }

    /**
     * Mélange stable : même ordre pour tous les étudiants et à chaque rechargement (graine tirée de la question),
     * pour que l'écran ne change pas pendant que l'étudiant relie.
     */
    private static List<Choix> melanger(List<Choix> elements, long graine) {
        List<Choix> copie = new ArrayList<>(elements);
        Collections.shuffle(copie, new Random(graine));
        return List.copyOf(copie);
    }
}

package fr.iutmontreuil.quizzard.features.quiz.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAArchiverRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAArchiver;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Supprimer une question depuis l'éditeur E3 (le front demande une confirmation avant) : retrouve la question de
 * l'enseignant, vérifie qu'aucune séance du quiz n'est en cours, puis l'archive et retire sa page de la dernière
 * version du cours. Tout ou rien, dans une seule transaction, lignes du cours et du quiz verrouillées.
 * <p>
 * La question n'est jamais effacée : ses réponses passées, les séances qui l'ont jouée et les versions passées du
 * cours la référencent encore. Ses images restent rattachées, comme pour une question remplacée par sa copie (UC4).
 * Action sensible (archivage), journalisée.
 */
@Service
public class ArchiverQuestionUseCase {

    private final QuestionAArchiverRepository questions;
    private final JournalEvenements journal;
    private final Clock horloge;

    public ArchiverQuestionUseCase(QuestionAArchiverRepository questions, JournalEvenements journal, Clock horloge) {
        this.questions = questions;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @throws QuestionIntrouvableException question inexistante, déjà archivée ou d'un autre enseignant (404)
     * @throws QuizEnSeanceException        une séance du quiz est en cours (409)
     */
    @Transactional
    public void executer(Long idQuestion, Long idEnseignant) {
        QuestionAArchiver question = questions.trouverPourArchivage(idQuestion, idEnseignant)
                .orElseThrow(QuestionIntrouvableException::new);
        question.verifierArchivable();

        int pagesRetirees = questions.archiver(question, LocalDateTime.now(horloge));

        // Aucune donnée personnelle ni texte saisi : des identifiants et des nombres.
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("cible", "question " + question.idQuestion());
        champs.put("idQuiz", question.idQuiz());
        champs.put("idCours", question.idCours());
        champs.put("verrouillee", question.estVerrouillee());
        champs.put("pagesRetirees", pagesRetirees);
        journal.actionSensible("question_archivee", champs);
    }
}

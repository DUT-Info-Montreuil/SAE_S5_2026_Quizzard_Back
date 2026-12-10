package fr.iutmontreuil.quizzard.features.quiz.application;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.DefinirDureeQuizDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DureesQuiz;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAMinuterRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuiz;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC5 « Définir la durée du quiz » : retrouve le quiz de l'enseignant, vérifie qu'aucune de ses séances n'est en
 * cours, contrôle la durée, l'applique, l'enregistre si elle a changé et trace l'événement. Tout ou rien, dans une
 * seule transaction, ligne du quiz verrouillée.
 * <p>
 * La durée propre d'une question se règle avec son barème (UC13, {@code PUT /api/questions/{idQuestion}/bareme}) ;
 * ici, seule la durée par défaut du quiz change, celle des questions qui n'ont pas la leur. Ce n'est pas une action
 * sensible : l'événement {@code duree_quiz_definie} va dans les logs, pas dans {@code journal_evenement}.
 */
@Service
public class DefinirDureeQuizUseCase {

    private final QuizAMinuterRepository quizzes;
    private final JournalEvenements journal;

    public DefinirDureeQuizUseCase(QuizAMinuterRepository quizzes, JournalEvenements journal) {
        this.quizzes = quizzes;
        this.journal = journal;
    }

    /**
     * @throws QuizIntrouvableException quiz inexistant, archivé, d'un cours archivé ou d'un autre enseignant (404)
     * @throws QuizEnSeanceException    une séance du quiz est en cours (409)
     * @throws DureeInvalideException   durée hors bornes, sur le champ {@code dureeParDefautSec} (422)
     */
    @Transactional
    public DureesQuiz executer(DefinirDureeQuizDto dto) {
        QuizAMinuter quiz = quizzes.trouverPourModification(dto.idQuiz(), dto.idEnseignant())
                .orElseThrow(QuizIntrouvableException::new);
        quiz.verifierModifiable();

        DureeQuiz duree = DureeQuiz.de(dto.dureeParDefautSec());
        boolean modifiee = quiz.definirDureeParDefaut(duree);
        if (modifiee) {
            quizzes.enregistrerDureeParDefaut(quiz);
        }

        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("idQuiz", quiz.idQuiz());
        champs.put("dureeParDefautSec", duree.secondes());
        champs.put("modifiee", modifiee);
        champs.put("questionsConcernees", quiz.nbQuestionsALaDureeDuQuiz());
        journal.evenement("duree_quiz_definie", champs);
        return DureesQuiz.de(quiz);
    }
}

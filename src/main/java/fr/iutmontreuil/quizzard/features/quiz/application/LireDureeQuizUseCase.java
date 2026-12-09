package fr.iutmontreuil.quizzard.features.quiz.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.DureesQuiz;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAMinuterRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizIntrouvableException;

/**
 * UC5, lecture : la durée par défaut d'un quiz de l'enseignant et la durée effective de chacune de ses questions, pour
 * remplir le formulaire et l'aperçu de E3. Lecture seule, sans verrou ni trace : rien ne change.
 */
@Service
public class LireDureeQuizUseCase {

    private final QuizAMinuterRepository quizzes;

    public LireDureeQuizUseCase(QuizAMinuterRepository quizzes) {
        this.quizzes = quizzes;
    }

    /**
     * @throws QuizIntrouvableException quiz inexistant, archivé, d'un cours archivé ou d'un autre enseignant (404)
     */
    @Transactional(readOnly = true)
    public DureesQuiz executer(Long idQuiz, Long idEnseignant) {
        return quizzes.trouver(idQuiz, idEnseignant)
                .map(DureesQuiz::de)
                .orElseThrow(QuizIntrouvableException::new);
    }
}

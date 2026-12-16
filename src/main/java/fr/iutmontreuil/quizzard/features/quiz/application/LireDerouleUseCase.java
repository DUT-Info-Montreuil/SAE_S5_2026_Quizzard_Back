package fr.iutmontreuil.quizzard.features.quiz.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.DerouleConfigure;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAConfigurerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizIntrouvableException;

/**
 * UC14, lecture : le déroulé actuel d'un quiz de l'enseignant et les écrans de toutes ses questions, à l'ouverture
 * de E3. Lecture seule, sans verrou ni trace ; un quiz en séance se lit ({@code modifiable} faux).
 */
@Service
public class LireDerouleUseCase {

    private final QuizAConfigurerRepository quizzes;

    public LireDerouleUseCase(QuizAConfigurerRepository quizzes) {
        this.quizzes = quizzes;
    }

    /**
     * @throws QuizIntrouvableException quiz inexistant, archivé ou d'un autre enseignant (404)
     */
    @Transactional(readOnly = true)
    public DerouleConfigure executer(Long idQuiz, Long idEnseignant) {
        return quizzes.trouver(idQuiz, idEnseignant)
                .map(quiz -> new DerouleConfigure(quiz.idQuiz(), quiz.deroule(), quiz.sequences(), false,
                        quiz.estModifiable()))
                .orElseThrow(QuizIntrouvableException::new);
    }
}

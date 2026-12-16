package fr.iutmontreuil.quizzard.features.quiz.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuDefini;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAEditerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAEditer;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;

/**
 * UC4, lecture : le type, l'énoncé, les réponses attendues et l'image actuels d'une question de l'enseignant, pour
 * remplir l'éditeur E3 avant « Enregistrer ». Lecture seule, sans verrou ni trace.
 */
@Service
public class LireContenuQuestionUseCase {

    private final QuestionAEditerRepository questions;

    public LireContenuQuestionUseCase(QuestionAEditerRepository questions) {
        this.questions = questions;
    }

    /**
     * @throws QuestionIntrouvableException question inexistante, archivée ou d'un autre enseignant (404)
     */
    @Transactional(readOnly = true)
    public ContenuDefini executer(Long idQuestion, Long idEnseignant) {
        QuestionAEditer question = questions.trouver(idQuestion, idEnseignant)
                .orElseThrow(QuestionIntrouvableException::new);
        return new ContenuDefini(questions.lire(idQuestion), null, question.completude(), false);
    }
}

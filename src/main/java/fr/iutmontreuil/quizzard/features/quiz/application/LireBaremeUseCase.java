package fr.iutmontreuil.quizzard.features.quiz.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.QuestionParametree;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAParametrerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;

/**
 * UC13, lecture : le barème et la durée actuels d'une question de l'enseignant, pour remplir le formulaire de E3
 * avant « Enregistrer ». Lecture seule, sans verrou ni trace : rien ne change.
 */
@Service
public class LireBaremeUseCase {

    private final QuestionAParametrerRepository questions;

    public LireBaremeUseCase(QuestionAParametrerRepository questions) {
        this.questions = questions;
    }

    /**
     * @throws QuestionIntrouvableException question inexistante, archivée ou d'un autre enseignant (404)
     */
    @Transactional(readOnly = true)
    public QuestionParametree executer(Long idQuestion, Long idEnseignant) {
        return questions.trouver(idQuestion, idEnseignant)
                .map(QuestionParametree::de)
                .orElseThrow(QuestionIntrouvableException::new);
    }
}

package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.classement.application.port.QuizClassables;
import fr.iutmontreuil.quizzard.features.classement.domain.QuizIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Règle de l'UC10 « Seuls les quiz de l'enseignant peuvent être reliés » : un quiz inexistant ou d'un autre
 * enseignant refuse toute la liaison. Les quiz archivés de l'enseignant restent reliables (leur historique compte).
 */
@Component
public class VerificationQuizRelies {

    private final QuizClassables quiz;
    private final JournalEvenements journal;

    public VerificationQuizRelies(QuizClassables quiz, JournalEvenements journal) {
        this.quiz = quiz;
        this.journal = journal;
    }

    /** @throws QuizIntrouvableException si un des quiz n'est pas à l'enseignant (404) */
    public void verifier(Long idEnseignant, Collection<Long> idQuiz) {
        if (idQuiz.isEmpty()) {
            return;
        }
        Set<Long> aLui = quiz.appartenantA(idEnseignant, idQuiz);
        long refuses = idQuiz.stream().filter(id -> !aLui.contains(id)).count();
        if (refuses > 0) {
            journal.regleRefusee("liaison_quiz_refusee", Map.of("nombreQuizRefuses", refuses));
            throw new QuizIntrouvableException();
        }
    }
}

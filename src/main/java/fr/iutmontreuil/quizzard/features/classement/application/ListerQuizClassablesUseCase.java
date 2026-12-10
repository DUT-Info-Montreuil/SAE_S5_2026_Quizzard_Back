package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.CoursClassable;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizClassable;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDecrit;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipationsRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.QuizClassables;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementCumule;
import fr.iutmontreuil.quizzard.features.classement.domain.Participation;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * Cases à cocher d'E4 (élément 4) : tous les quiz de l'enseignant regroupés par cours, avec le nombre de
 * participants de leurs séances closes. Les quiz et cours archivés sont présents et signalés : leur historique
 * reste classable, le front choisit de les montrer ou non.
 */
@Service
public class ListerQuizClassablesUseCase {

    private final EnseignantConnecte enseignant;
    private final QuizClassables quiz;
    private final ParticipationsRepository participations;

    public ListerQuizClassablesUseCase(EnseignantConnecte enseignant, QuizClassables quiz,
                                       ParticipationsRepository participations) {
        this.enseignant = enseignant;
        this.quiz = quiz;
        this.participations = participations;
    }

    @Transactional(readOnly = true)
    public List<CoursClassable> executer() {
        List<QuizDecrit> lesQuiz = quiz.listerDeLEnseignant(enseignant.idEnseignant());
        Map<Long, List<Participation>> parQuiz = participations
                .seancesCloses(lesQuiz.stream().map(QuizDecrit::idQuiz).toList()).stream()
                .collect(Collectors.groupingBy(Participation::idQuiz));

        Map<Long, List<QuizDecrit>> parCours = lesQuiz.stream()
                .collect(Collectors.groupingBy(QuizDecrit::idCours, LinkedHashMap::new, Collectors.toList()));
        List<CoursClassable> resultat = new ArrayList<>(parCours.size());
        parCours.forEach((idCours, quizDuCours) -> {
            QuizDecrit premier = quizDuCours.getFirst();
            resultat.add(new CoursClassable(idCours, premier.titreCours(), premier.coursArchive(),
                    quizDuCours.stream().map(q -> new QuizClassable(q.idQuiz(), q.titre(), q.archive(),
                            ClassementCumule.personnesDistinctes(parQuiz.getOrDefault(q.idQuiz(), List.of()))))
                            .toList()));
        });
        return resultat;
    }
}

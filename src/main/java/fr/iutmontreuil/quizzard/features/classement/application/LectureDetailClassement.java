package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDuClassement;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipationsRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.QuizClassables;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementCumule;
import fr.iutmontreuil.quizzard.features.classement.domain.Participation;

/**
 * Détail d'un classement (UC10) : ses quiz reliés et ses lignes, recalculées à chaque lecture à partir des séances
 * closes. Partagé par la consultation, la création et la modification, qui renvoient toutes le même détail. Ne
 * vérifie pas le propriétaire : le cas d'usage appelant l'a déjà fait.
 */
@Component
public class LectureDetailClassement {

    private final QuizClassables quiz;
    private final ParticipationsRepository participations;

    public LectureDetailClassement(QuizClassables quiz, ParticipationsRepository participations) {
        this.quiz = quiz;
        this.participations = participations;
    }

    public ClassementDetaille de(Classement classement) {
        List<Participation> lues = participations.seancesCloses(classement.idQuiz());
        Map<Long, Long> seancesParQuiz = lues.stream()
                .collect(Collectors.groupingBy(Participation::idQuiz,
                        Collectors.mapping(Participation::idSession, Collectors.collectingAndThen(
                                Collectors.toSet(), s -> (long) s.size()))));
        List<QuizDuClassement> relies = quiz.decrire(classement.idQuiz()).stream()
                .map(q -> new QuizDuClassement(q.idQuiz(), q.titre(), q.archive(), q.idCours(), q.titreCours(),
                        Math.toIntExact(seancesParQuiz.getOrDefault(q.idQuiz(), 0L))))
                .toList();
        int nombreCours = (int) relies.stream().map(QuizDuClassement::idCours).filter(Objects::nonNull)
                .distinct().count();
        return new ClassementDetaille(classement.idClassement(), classement.nom(), classement.cumule(), relies,
                nombreCours, ClassementCumule.calculer(lues));
    }
}

package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.application.dto.CoursClassable;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizClassable;

/** Élément de {@code GET /api/classements/quiz} : un cours et ses quiz à cocher (E4, élément 4). */
record CoursClassableResponse(Long idCours, String titre, boolean archive, List<Quiz> quiz) {

    record Quiz(Long idQuiz, String titre, boolean archive, int nombreParticipants) {

        static Quiz de(QuizClassable q) {
            return new Quiz(q.idQuiz(), q.titre(), q.archive(), q.nombreParticipants());
        }
    }

    static CoursClassableResponse de(CoursClassable c) {
        return new CoursClassableResponse(c.idCours(), c.titre(), c.archive(),
                c.quiz().stream().map(Quiz::de).toList());
    }
}

package fr.iutmontreuil.quizzard.features.classement.application.dto;

import java.util.List;

/** Groupe de cases à cocher d'E4 : un cours de l'enseignant et ses quiz. */
public record CoursClassable(Long idCours, String titre, boolean archive, List<QuizClassable> quiz) {

    public CoursClassable {
        quiz = List.copyOf(quiz);
    }
}

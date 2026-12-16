package fr.iutmontreuil.quizzard.features.classement.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.domain.ClassementCumule;

/**
 * Classement enregistré et ses lignes calculées (UC10, détail d'E4).
 *
 * @param quiz        quiz reliés, triés par cours puis par quiz
 * @param nombreCours cours distincts des quiz reliés
 */
public record ClassementDetaille(Long idClassement, String nom, boolean cumule, List<QuizDuClassement> quiz,
                                 int nombreCours, ClassementCumule classement) {

    public ClassementDetaille {
        quiz = List.copyOf(quiz);
    }
}

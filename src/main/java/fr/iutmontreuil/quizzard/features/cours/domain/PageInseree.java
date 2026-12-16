package fr.iutmontreuil.quizzard.features.cours.domain;

/**
 * Page insérée d'une version, telle que listée pour l'éditeur (E3) : page de quiz ou page de classement.
 *
 * @param idQuestion    question portée par une page de quiz ({@code null} pour une page de classement)
 * @param idQuiz        quiz de cette question ({@code null} pour une page de classement)
 * @param titreQuiz     titre de ce quiz ({@code null} pour une page de classement)
 * @param idClassement  classement affiché par une page de classement ({@code null} pour une page de quiz)
 * @param nomClassement nom de ce classement ({@code null} pour une page de quiz)
 */
public record PageInseree(Long idPage, int numeroPage, int ordre, TypePage type, Long idQuestion, Long idQuiz,
                          String titreQuiz, Long idClassement, String nomClassement) {

    public enum TypePage {
        QUIZ,
        CLASSEMENT
    }
}

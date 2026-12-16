package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Objects;

/**
 * Question que l'enseignant supprime depuis l'éditeur E3 : elle est archivée, jamais effacée, car ses réponses passées
 * et les séances qui l'ont jouée ({@code seance_question}) en dépendent. Une question verrouillée (déjà jouée) peut
 * être archivée ; seule une séance en cours du quiz l'empêche.
 */
public class QuestionAArchiver {

    private final Long idQuestion;
    private final Long idQuiz;
    private final Long idCours;
    private final boolean quizEnSeance;
    private final boolean verrouillee;

    /**
     * @param quizEnSeance vrai si une séance du quiz est lancée et pas encore terminée
     * @param verrouillee  vrai si la question a déjà été jouée
     */
    public QuestionAArchiver(Long idQuestion, Long idQuiz, Long idCours, boolean quizEnSeance, boolean verrouillee) {
        this.idQuestion = Objects.requireNonNull(idQuestion);
        this.idQuiz = Objects.requireNonNull(idQuiz);
        this.idCours = Objects.requireNonNull(idCours);
        this.quizEnSeance = quizEnSeance;
        this.verrouillee = verrouillee;
    }

    /**
     * Refuse l'archivage pendant une séance du quiz : ses participants répondent peut-être à cette question.
     *
     * @throws QuizEnSeanceException si une séance du quiz n'est pas terminée
     */
    public void verifierArchivable() {
        if (quizEnSeance) {
            throw new QuizEnSeanceException();
        }
    }

    public Long idQuestion() {
        return idQuestion;
    }

    public Long idQuiz() {
        return idQuiz;
    }

    public Long idCours() {
        return idCours;
    }

    public boolean estVerrouillee() {
        return verrouillee;
    }
}

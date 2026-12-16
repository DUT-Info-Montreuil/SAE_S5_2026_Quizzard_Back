package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.List;
import java.util.Objects;

/**
 * Quiz vu par la définition de sa durée (UC5) : sa durée par défaut, la durée propre de chacune de ses questions non
 * archivées et la présence d'une séance non terminée.
 * <p>
 * La durée propre d'une question se règle avec son barème (UC13) ; ce quiz ne la modifie pas, il sert à calculer la
 * durée effective de chaque question pour l'aperçu de E3. La durée effective est copiée dans la séance à son
 * lancement ({@code seance_question.duree_sec}) : changer la durée du quiz entre deux séances ne touche pas les
 * séances passées.
 */
public class QuizAMinuter {

    /** Durée propre d'une question du quiz, ou absente : la question prend alors celle du quiz. */
    public record QuestionMinutee(Long idQuestion, DureeQuestion duree) {

        public QuestionMinutee {
            Objects.requireNonNull(idQuestion);
            Objects.requireNonNull(duree);
        }
    }

    private final Long idQuiz;
    private final boolean quizEnSeance;
    private DureeQuiz dureeParDefaut;
    private final List<QuestionMinutee> questions;

    /**
     * @param quizEnSeance vrai si une séance du quiz est lancée et pas encore terminée
     * @param questions    questions non archivées du quiz, dans l'ordre où E3 les reçoit
     */
    public QuizAMinuter(Long idQuiz, boolean quizEnSeance, DureeQuiz dureeParDefaut, List<QuestionMinutee> questions) {
        this.idQuiz = Objects.requireNonNull(idQuiz);
        this.quizEnSeance = quizEnSeance;
        this.dureeParDefaut = Objects.requireNonNull(dureeParDefaut);
        this.questions = List.copyOf(questions);
    }

    /**
     * Refuse la modification pendant une séance du quiz : ses questions sont chronométrées avec cette durée.
     *
     * @throws QuizEnSeanceException si une séance du quiz n'est pas terminée
     */
    public void verifierModifiable() {
        if (quizEnSeance) {
            throw new QuizEnSeanceException();
        }
    }

    /** Vrai si aucune séance du quiz n'est en cours : E3 peut alors activer « Enregistrer ». */
    public boolean estModifiable() {
        return !quizEnSeance;
    }

    /**
     * Applique la nouvelle durée par défaut.
     *
     * @return vrai si elle diffère de l'ancienne : sinon rien n'est à écrire (route idempotente)
     * @throws QuizEnSeanceException si une séance du quiz n'est pas terminée
     */
    public boolean definirDureeParDefaut(DureeQuiz nouvelle) {
        Objects.requireNonNull(nouvelle);
        verifierModifiable();
        if (nouvelle.equals(dureeParDefaut)) {
            return false;
        }
        dureeParDefaut = nouvelle;
        return true;
    }

    /** Durée appliquée en séance à cette question : la sienne, sinon celle du quiz. */
    public int dureeEffectiveSec(QuestionMinutee question) {
        return question.duree().estCelleDuQuiz() ? dureeParDefaut.secondes() : question.duree().secondes();
    }

    /** Nombre de questions qui reprennent la durée du quiz : celles qu'un changement de durée touche. */
    public long nbQuestionsALaDureeDuQuiz() {
        return questions.stream().filter(q -> q.duree().estCelleDuQuiz()).count();
    }

    public Long idQuiz() {
        return idQuiz;
    }

    public DureeQuiz dureeParDefaut() {
        return dureeParDefaut;
    }

    public List<QuestionMinutee> questions() {
        return questions;
    }
}

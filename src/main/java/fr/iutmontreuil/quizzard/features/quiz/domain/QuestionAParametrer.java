package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Objects;

/**
 * Question vue par le paramétrage de son barème (UC13) : son type, l'état de son quiz (séance en cours ou non) et
 * la durée par défaut du quiz, qui sert quand la question n'a pas de durée propre.
 * <p>
 * Le barème reste modifiable entre deux séances : seuls l'énoncé et les réponses attendues sont verrouillés après
 * la première séance.
 */
public class QuestionAParametrer {

    private final Long idQuestion;
    private final Long idQuiz;
    private final TypeQuestion type;
    private final boolean quizEnSeance;
    private final int dureeParDefautQuizSec;
    private Bareme bareme;
    private DureeQuestion duree;

    /**
     * @param quizEnSeance          vrai si une séance du quiz est lancée et pas encore terminée
     * @param dureeParDefautQuizSec durée par défaut du quiz, strictement positive
     */
    public QuestionAParametrer(Long idQuestion, Long idQuiz, TypeQuestion type, boolean quizEnSeance,
                               int dureeParDefautQuizSec, Bareme bareme, DureeQuestion duree) {
        if (dureeParDefautQuizSec <= 0) {
            throw new IllegalArgumentException("dureeParDefautQuizSec doit être positive : " + dureeParDefautQuizSec);
        }
        this.idQuestion = idQuestion;
        this.idQuiz = idQuiz;
        this.type = Objects.requireNonNull(type);
        this.quizEnSeance = quizEnSeance;
        this.dureeParDefautQuizSec = dureeParDefautQuizSec;
        this.bareme = Objects.requireNonNull(bareme);
        this.duree = Objects.requireNonNull(duree);
    }

    /**
     * Refuse la modification pendant une séance du quiz : ses participants répondent avec ce barème.
     *
     * @throws QuizEnSeanceException si une séance du quiz n'est pas terminée
     */
    public void verifierModifiable() {
        if (quizEnSeance) {
            throw new QuizEnSeanceException();
        }
    }

    /**
     * Applique le barème et la durée, après avoir vérifié qu'ils conviennent au type de la question.
     *
     * @throws BaremeInvalideException si des points partiels sont demandés pour une réponse libre
     */
    public void parametrer(Bareme nouveauBareme, DureeQuestion nouvelleDuree) {
        Objects.requireNonNull(nouveauBareme);
        Objects.requireNonNull(nouvelleDuree);
        if (type == TypeQuestion.REPONSE_LIBRE && nouveauBareme.pointsPartiels()) {
            throw BaremeInvalideException.pointsPartielsSansObjet();
        }
        this.bareme = nouveauBareme;
        this.duree = nouvelleDuree;
    }

    /** Vrai si aucune séance du quiz n'est en cours : E3 peut alors activer « Enregistrer ». */
    public boolean estModifiable() {
        return !quizEnSeance;
    }

    /** Durée appliquée en séance : celle de la question, sinon celle du quiz. */
    public int dureeEffectiveSec() {
        return duree.estCelleDuQuiz() ? dureeParDefautQuizSec : duree.secondes();
    }

    public Long idQuestion() {
        return idQuestion;
    }

    public Long idQuiz() {
        return idQuiz;
    }

    public TypeQuestion type() {
        return type;
    }

    public Bareme bareme() {
        return bareme;
    }

    public DureeQuestion duree() {
        return duree;
    }
}

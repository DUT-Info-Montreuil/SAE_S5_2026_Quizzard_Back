package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Objects;

/**
 * Question vue par le choix de son type et la saisie de son contenu (UC4), sur le modèle de
 * {@link QuestionAParametrer} : son contenu, son image, l'indicateur {@code verrouillee} et l'état de son quiz.
 * <p>
 * Dès la première séance du quiz, l'énoncé et le contenu attendu sont figés ({@code verrouillee}) : une modification
 * crée alors une copie ({@link #dupliquer}), et l'ancienne question reste avec ses réponses.
 */
public class QuestionAEditer {

    private final Long idQuestion;
    private final Long idQuiz;
    private final boolean quizEnSeance;
    private final boolean verrouillee;
    private ContenuQuestion contenu;
    private Long idImage;
    private boolean pointsPartiels;

    /**
     * @param idQuestion     identifiant, ou {@code null} pour une copie pas encore enregistrée
     * @param quizEnSeance   vrai si une séance du quiz est lancée et pas encore terminée
     * @param idImage        image de la question, ou {@code null}
     * @param pointsPartiels points partiels du barème (UC13), remis à faux pour une réponse libre
     */
    public QuestionAEditer(Long idQuestion, Long idQuiz, boolean quizEnSeance, boolean verrouillee,
                           ContenuQuestion contenu, Long idImage, boolean pointsPartiels) {
        this.idQuestion = idQuestion;
        this.idQuiz = Objects.requireNonNull(idQuiz);
        this.quizEnSeance = quizEnSeance;
        this.verrouillee = verrouillee;
        this.contenu = Objects.requireNonNull(contenu);
        this.idImage = idImage;
        this.pointsPartiels = pointsPartiels;
    }

    /**
     * Refuse la modification pendant une séance du quiz : ses participants répondent à cette question.
     *
     * @throws QuizEnSeanceException si une séance du quiz n'est pas terminée
     */
    public void verifierModifiable() {
        if (quizEnSeance) {
            throw new QuizEnSeanceException();
        }
    }

    /**
     * Vérifie que l'image peut illustrer cette question : orpheline, ou déjà la sienne.
     *
     * @throws ImageDejaRattacheeException si elle illustre une autre question
     */
    public void verifierImageRattachable(Image image) {
        if (image != null && image.estRattacheeAUneAutreQue(idQuestion)) {
            throw new ImageDejaRattacheeException();
        }
    }

    /** Vrai si ce contenu et cette image sont déjà ceux de la question : l'enregistrement ne change rien. */
    public boolean aDeja(ContenuQuestion autreContenu, Long autreIdImage) {
        return contenu.equals(autreContenu) && Objects.equals(idImage, autreIdImage);
    }

    /**
     * Copie non verrouillée de cette question verrouillée, dans le même quiz, avec le même contenu et la même image ;
     * le barème, la durée et les écrans intermédiaires sont copiés à l'enregistrement. Sans identifiant tant qu'elle
     * n'est pas enregistrée.
     */
    public QuestionAEditer dupliquer() {
        return new QuestionAEditer(null, idQuiz, false, false, contenu, idImage, pointsPartiels);
    }

    /**
     * Applique le type, l'énoncé, le contenu et l'image. Changer de type remplace le contenu de l'ancien type ;
     * l'énoncé et l'image sont ceux reçus.
     *
     * @param image image de la question, ou {@code null} pour la retirer
     * @return vrai si les points partiels ont été remis à faux, la question devenant une réponse libre
     * @throws ImageDejaRattacheeException si l'image illustre une autre question
     */
    public boolean definirContenu(ContenuQuestion nouveauContenu, Image image) {
        Objects.requireNonNull(nouveauContenu);
        verifierImageRattachable(image);
        this.contenu = nouveauContenu;
        this.idImage = image == null ? null : image.idImage();
        if (nouveauContenu.type() == TypeQuestion.REPONSE_LIBRE && pointsPartiels) {
            pointsPartiels = false;
            return true;
        }
        return false;
    }

    public Completude completude() {
        return contenu.completude();
    }

    public Long idQuestion() {
        return idQuestion;
    }

    public Long idQuiz() {
        return idQuiz;
    }

    public boolean estVerrouillee() {
        return verrouillee;
    }

    public ContenuQuestion contenu() {
        return contenu;
    }

    public Long idImage() {
        return idImage;
    }

    public boolean pointsPartiels() {
        return pointsPartiels;
    }
}

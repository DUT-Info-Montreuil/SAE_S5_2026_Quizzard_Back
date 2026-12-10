package fr.iutmontreuil.quizzard.features.quiz.infrastructure.persistance;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAMinuterRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuiz;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter.QuestionMinutee;

/**
 * Durée d'un quiz (UC5), en SQL. Comme pour le barème (UC13), la ligne du quiz est verrouillée avant de chercher une
 * séance en cours : la recherche, faite par une seconde requête, voit ainsi toute séance validée avant l'obtention du
 * verrou, et un lancement concurrent (UC7, même verrou) attend la fin de l'enregistrement.
 */
@Repository
class PostgresQuizAMinuterRepository implements QuizAMinuterRepository {

    private static final String SELECTION = """
            SELECT z.id_quiz, z.duree_par_defaut_sec
              FROM quiz z
              JOIN cours c ON c.id_cours = z.id_cours
             WHERE z.id_quiz = :idQuiz
               AND c.id_enseignant = :idEnseignant
               AND NOT z.archive AND NOT c.archive
            """;

    private final JdbcClient jdbc;

    PostgresQuizAMinuterRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ligne du quiz, avant la lecture de ses questions et la recherche d'une séance en cours. */
    private record Ligne(Long idQuiz, int dureeParDefautSec) {
    }

    @Override
    public Optional<QuizAMinuter> trouver(Long idQuiz, Long idEnseignant) {
        return chercher(SELECTION, idQuiz, idEnseignant);
    }

    @Override
    public Optional<QuizAMinuter> trouverPourModification(Long idQuiz, Long idEnseignant) {
        return chercher(SELECTION + " FOR UPDATE OF z", idQuiz, idEnseignant);
    }

    private Optional<QuizAMinuter> chercher(String sql, Long idQuiz, Long idEnseignant) {
        return jdbc.sql(sql)
                .param("idQuiz", idQuiz)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new Ligne(l.getLong("id_quiz"), l.getInt("duree_par_defaut_sec")))
                .optional()
                .map(l -> new QuizAMinuter(l.idQuiz(), quizEnSeance(l.idQuiz()), new DureeQuiz(l.dureeParDefautSec()),
                        questions(l.idQuiz())));
    }

    /** Questions non archivées du quiz, par identifiant (même ordre que le déroulé de l'UC14). */
    private List<QuestionMinutee> questions(Long idQuiz) {
        return jdbc.sql("""
                        SELECT id_question, duree_sec FROM question
                         WHERE id_quiz = :idQuiz AND NOT archivee
                         ORDER BY id_question
                        """)
                .param("idQuiz", idQuiz)
                .query((l, i) -> new QuestionMinutee(l.getLong("id_question"),
                        new DureeQuestion(l.getObject("duree_sec", Integer.class))))
                .list();
    }

    /** Séance lancée et pas encore terminée : préparée (première question pas encore ouverte) ou en cours. */
    private boolean quizEnSeance(Long idQuiz) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_quiz WHERE id_quiz = :idQuiz AND etat <> 'CLOTUREE')")
                .param("idQuiz", idQuiz)
                .query(Boolean.class)
                .single();
    }

    @Override
    public void enregistrerDureeParDefaut(QuizAMinuter quiz) {
        jdbc.sql("UPDATE quiz SET duree_par_defaut_sec = :duree WHERE id_quiz = :idQuiz")
                .param("duree", quiz.dureeParDefaut().secondes())
                .param("idQuiz", quiz.idQuiz())
                .update();
    }
}

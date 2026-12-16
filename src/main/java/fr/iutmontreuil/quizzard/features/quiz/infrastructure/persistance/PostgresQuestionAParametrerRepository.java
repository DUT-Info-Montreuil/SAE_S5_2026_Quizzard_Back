package fr.iutmontreuil.quizzard.features.quiz.infrastructure.persistance;

import java.sql.Types;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAParametrerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAParametrer;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;

/**
 * Barème d'une question (UC13), en SQL. La ligne du quiz est verrouillée avant de chercher une séance en cours : la
 * recherche, faite par une seconde requête, voit ainsi toute séance validée avant l'obtention du verrou.
 */
@Repository
class PostgresQuestionAParametrerRepository implements QuestionAParametrerRepository {

    private final JdbcClient jdbc;

    PostgresQuestionAParametrerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ligne de la question et de son quiz, avant de chercher une séance en cours. */
    private record Ligne(Long idQuestion, Long idQuiz, TypeQuestion type, int dureeParDefautQuizSec, Bareme bareme,
                         DureeQuestion duree) {
    }

    private static final String SELECTION = """
            SELECT q.id_question, q.id_quiz, q.type, q.duree_sec, q.points_max, q.decroissance_temps,
                   q.points_partiels, z.duree_par_defaut_sec
              FROM question q
              JOIN quiz z ON z.id_quiz = q.id_quiz
              JOIN cours c ON c.id_cours = z.id_cours
             WHERE q.id_question = :idQuestion
               AND c.id_enseignant = :idEnseignant
               AND NOT q.archivee AND NOT z.archive AND NOT c.archive
            """;

    @Override
    public Optional<QuestionAParametrer> trouver(Long idQuestion, Long idEnseignant) {
        return chercher(SELECTION, idQuestion, idEnseignant);
    }

    @Override
    public Optional<QuestionAParametrer> trouverPourModification(Long idQuestion, Long idEnseignant) {
        return chercher(SELECTION + " FOR UPDATE OF z", idQuestion, idEnseignant);
    }

    private Optional<QuestionAParametrer> chercher(String sql, Long idQuestion, Long idEnseignant) {
        return jdbc.sql(sql)
                .param("idQuestion", idQuestion)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new Ligne(l.getLong("id_question"), l.getLong("id_quiz"),
                        TypeQuestion.valueOf(l.getString("type")), l.getInt("duree_par_defaut_sec"),
                        new Bareme(l.getInt("points_max"), l.getBoolean("decroissance_temps"),
                                l.getBoolean("points_partiels")),
                        new DureeQuestion(l.getObject("duree_sec", Integer.class))))
                .optional()
                .map(l -> new QuestionAParametrer(l.idQuestion(), l.idQuiz(), l.type(), quizEnSeance(l.idQuiz()),
                        l.dureeParDefautQuizSec(), l.bareme(), l.duree()));
    }

    /** Séance lancée et pas encore terminée : préparée (première question pas encore ouverte) ou en cours. */
    private boolean quizEnSeance(Long idQuiz) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_quiz WHERE id_quiz = :idQuiz AND etat <> 'CLOTUREE')")
                .param("idQuiz", idQuiz)
                .query(Boolean.class)
                .single();
    }

    @Override
    public void enregistrerBareme(QuestionAParametrer question) {
        jdbc.sql("""
                        UPDATE question
                           SET points_max = :pointsMax, decroissance_temps = :decroissance,
                               points_partiels = :partiels, duree_sec = :dureeSec
                         WHERE id_question = :idQuestion
                        """)
                .param("pointsMax", question.bareme().pointsMax())
                .param("decroissance", question.bareme().decroissanceTemps())
                .param("partiels", question.bareme().pointsPartiels())
                .param("dureeSec", question.duree().secondes(), Types.INTEGER)
                .param("idQuestion", question.idQuestion())
                .update();
    }
}

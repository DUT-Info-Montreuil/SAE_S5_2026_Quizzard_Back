package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDecrit;
import fr.iutmontreuil.quizzard.features.classement.application.port.QuizClassables;

/**
 * Lecture seule des tables {@code quiz} et {@code cours} : l'enseignant d'un quiz est celui de son cours. La feature
 * classement n'importe jamais l'infrastructure des features cours et quiz.
 */
@Repository
class PostgresQuizClassables implements QuizClassables {

    private static final String SELECTION = """
            SELECT z.id_quiz, z.titre, z.archive, c.id_cours, c.titre AS titre_cours, c.archive AS cours_archive
              FROM quiz z
              JOIN cours c ON c.id_cours = z.id_cours
            """;
    private static final String TRI = " ORDER BY lower(c.titre), c.id_cours, lower(z.titre), z.id_quiz";

    private final JdbcClient jdbc;

    PostgresQuizClassables(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<Long> appartenantA(Long idEnseignant, Collection<Long> idQuiz) {
        if (idQuiz.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.sql("""
                        SELECT z.id_quiz FROM quiz z JOIN cours c ON c.id_cours = z.id_cours
                         WHERE c.id_enseignant = :idEnseignant AND z.id_quiz IN (:quiz)
                        """)
                .param("idEnseignant", idEnseignant).param("quiz", List.copyOf(idQuiz))
                .query(Long.class)
                .list());
    }

    @Override
    public List<QuizDecrit> decrire(Collection<Long> idQuiz) {
        if (idQuiz.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(SELECTION + " WHERE z.id_quiz IN (:quiz)" + TRI)
                .param("quiz", List.copyOf(idQuiz))
                .query((l, i) -> lire(l))
                .list();
    }

    @Override
    public List<QuizDecrit> listerDeLEnseignant(Long idEnseignant) {
        return jdbc.sql(SELECTION + " WHERE c.id_enseignant = :idEnseignant" + TRI)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> lire(l))
                .list();
    }

    private static QuizDecrit lire(ResultSet l) throws SQLException {
        return new QuizDecrit(l.getLong("id_quiz"), l.getString("titre"), l.getBoolean("archive"),
                l.getLong("id_cours"), l.getString("titre_cours"), l.getBoolean("cours_archive"));
    }
}

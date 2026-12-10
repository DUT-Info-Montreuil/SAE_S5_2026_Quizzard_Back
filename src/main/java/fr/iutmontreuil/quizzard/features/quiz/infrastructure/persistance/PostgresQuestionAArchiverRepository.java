package fr.iutmontreuil.quizzard.features.quiz.infrastructure.persistance;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAArchiverRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAArchiver;

/**
 * Archivage d'une question, en SQL. La ligne du cours est verrouillée avant celle du quiz : le retrait et le
 * déplacement d'une page (feature {@code cours}) verrouillent le cours, le lancement d'une séance (UC7) et l'édition
 * d'une question (UC4, UC13) verrouillent le quiz ; aucun ne prend les deux dans l'autre ordre.
 */
@Repository
class PostgresQuestionAArchiverRepository implements QuestionAArchiverRepository {

    private static final String PROPRIETAIRE = """
              FROM question q
              JOIN quiz z ON z.id_quiz = q.id_quiz
              JOIN cours c ON c.id_cours = z.id_cours
             WHERE q.id_question = :idQuestion
               AND c.id_enseignant = :idEnseignant
               AND NOT q.archivee AND NOT z.archive AND NOT c.archive
            """;

    private final JdbcClient jdbc;

    PostgresQuestionAArchiverRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record Ligne(Long idQuestion, Long idQuiz, Long idCours, boolean verrouillee) {
    }

    @Override
    public Optional<QuestionAArchiver> trouverPourArchivage(Long idQuestion, Long idEnseignant) {
        boolean coursVerrouille = jdbc.sql("SELECT c.id_cours " + PROPRIETAIRE + " FOR UPDATE OF c")
                .param("idQuestion", idQuestion)
                .param("idEnseignant", idEnseignant)
                .query(Long.class)
                .optional()
                .isPresent();
        if (!coursVerrouille) {
            return Optional.empty();
        }
        // Relue une fois le cours verrouillé : un archivage concurrent de la même question est vu ici (404).
        return jdbc.sql("SELECT q.id_question, q.id_quiz, c.id_cours, q.verrouillee " + PROPRIETAIRE
                        + " FOR UPDATE OF z")
                .param("idQuestion", idQuestion)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new Ligne(l.getLong("id_question"), l.getLong("id_quiz"), l.getLong("id_cours"),
                        l.getBoolean("verrouillee")))
                .optional()
                .map(l -> new QuestionAArchiver(l.idQuestion(), l.idQuiz(), l.idCours(), quizEnSeance(l.idQuiz()),
                        l.verrouillee()));
    }

    /** Séance lancée et pas encore terminée : préparée (première question pas encore ouverte) ou en cours. */
    private boolean quizEnSeance(Long idQuiz) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_quiz WHERE id_quiz = :idQuiz AND etat <> 'CLOTUREE')")
                .param("idQuiz", idQuiz)
                .query(Boolean.class)
                .single();
    }

    /** Emplacement d'une page retirée, à renuméroter. */
    private record Emplacement(Long idVersion, int numeroPage) {
    }

    @Override
    public int archiver(QuestionAArchiver question, LocalDateTime maintenant) {
        jdbc.sql("UPDATE question SET archivee = TRUE WHERE id_question = :idQuestion")
                .param("idQuestion", question.idQuestion())
                .update();
        // Seule la dernière version du cours perd sa page : les versions passées gardent la question jouée.
        List<Emplacement> retirees = jdbc.sql("""
                        DELETE FROM page_inseree
                         WHERE id_question = :idQuestion
                           AND id_version = (SELECT id_version FROM version_cours WHERE id_cours = :idCours
                                              ORDER BY numero DESC LIMIT 1)
                        RETURNING id_version, numero_page
                        """)
                .param("idQuestion", question.idQuestion())
                .param("idCours", question.idCours())
                .query((l, i) -> new Emplacement(l.getLong("id_version"), l.getInt("numero_page")))
                .list();
        for (Emplacement emplacement : retirees) {
            recaler(emplacement);
        }
        if (!retirees.isEmpty()) {
            jdbc.sql("UPDATE cours SET date_modification = :maintenant WHERE id_cours = :idCours")
                    .param("maintenant", maintenant)
                    .param("idCours", question.idCours())
                    .update();
        }
        return retirees.size();
    }

    /**
     * Rangs 0, 1, 2… des pages restées au même endroit, dans leur ordre actuel, en une requête (contrainte de position
     * différée), comme le retrait d'une page (feature {@code cours}).
     */
    private void recaler(Emplacement emplacement) {
        jdbc.sql("""
                        UPDATE page_inseree p SET ordre = r.rang - 1
                          FROM (SELECT id_page, row_number() OVER (ORDER BY ordre, id_page) AS rang
                                  FROM page_inseree
                                 WHERE id_version = :idVersion AND numero_page = :page) r
                         WHERE p.id_page = r.id_page
                        """)
                .param("idVersion", emplacement.idVersion())
                .param("page", emplacement.numeroPage())
                .update();
    }
}

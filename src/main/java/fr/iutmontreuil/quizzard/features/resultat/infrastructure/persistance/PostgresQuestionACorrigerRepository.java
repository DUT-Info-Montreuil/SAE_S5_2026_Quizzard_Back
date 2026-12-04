package fr.iutmontreuil.quizzard.features.resultat.infrastructure.persistance;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.resultat.application.port.QuestionACorrigerRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionACorriger;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import fr.iutmontreuil.quizzard.features.seance.domain.Motif;

/**
 * Question jouée dans la séance (UC16) : la copie figée au lancement ({@code seance_question}) dit qu'elle en fait
 * partie et donne le barème et la durée ; la table {@code question} ne fournit que le type et l'énoncé.
 */
@Repository
class PostgresQuestionACorrigerRepository implements QuestionACorrigerRepository {

    private final JdbcClient jdbc;

    PostgresQuestionACorrigerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ligne de la question, avant la lecture de ses motifs. */
    private record Ligne(Long idQuestion, TypeQuestion type, String enonce, Bareme bareme, int dureeSec) {
    }

    @Override
    public Optional<QuestionACorriger> trouver(Long idSession, Long idQuestion) {
        return jdbc.sql("""
                        SELECT q.id_question, q.type, q.enonce,
                               f.points_max, f.decroissance_temps, f.points_partiels, f.duree_sec
                          FROM seance_question f
                          JOIN question q ON q.id_question = f.id_question
                         WHERE f.id_session = :idSession AND f.id_question = :idQuestion
                        """)
                .param("idSession", idSession)
                .param("idQuestion", idQuestion)
                .query((l, i) -> new Ligne(l.getLong("id_question"), TypeQuestion.valueOf(l.getString("type")),
                        l.getString("enonce"), new Bareme(l.getInt("points_max"), l.getBoolean("decroissance_temps"),
                        l.getBoolean("points_partiels")), l.getInt("duree_sec")))
                .optional()
                .map(l -> new QuestionACorriger(l.idQuestion(), l.type(), l.enonce(), l.bareme(), l.dureeSec(),
                        motifs(l.idQuestion())));
    }

    private List<Motif> motifs(Long idQuestion) {
        return jdbc.sql("SELECT motif, mode_motif FROM motif WHERE id_question = :idQuestion ORDER BY id_motif")
                .param("idQuestion", idQuestion)
                .query((l, i) -> new Motif(l.getString("motif"), ModeMotif.valueOf(l.getString("mode_motif"))))
                .list();
    }
}

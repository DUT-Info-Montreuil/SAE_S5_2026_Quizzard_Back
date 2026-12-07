package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.ScoreAClasser;
import fr.iutmontreuil.quizzard.features.classement.domain.SeanceAClasser;

/**
 * Séance et scores lus en SQL dans les tables de la séance : la feature {@code classement} n'importe jamais
 * l'infrastructure de la feature {@code seance}. L'enseignant est celui du cours du quiz joué ; l'ordre des
 * questions est celui des pages de quiz de la version projetée (page du PDF, puis rang), comme dans la séance.
 */
@Repository
class PostgresClassementSeanceRepository implements ClassementSeanceRepository {

    /** Identifiant d'aucune question : les agrégats filtrés sur lui valent 0. */
    private static final long AUCUNE = 0L;

    private final JdbcClient jdbc;

    PostgresClassementSeanceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<SeanceAClasser> trouver(Long idSession) {
        record Ligne(Long idSession, Long idEnseignant, String titre, int position, boolean ouverte) {
        }
        return jdbc.sql("""
                        SELECT s.id_session, c.id_enseignant, z.titre, s.position_courante,
                               (s.etat = 'EN_COURS' AND s.echeance_question IS NOT NULL) AS ouverte
                          FROM session_quiz s
                          JOIN quiz z ON z.id_quiz = s.id_quiz
                          JOIN cours c ON c.id_cours = z.id_cours
                         WHERE s.id_session = :idSession
                        """)
                .param("idSession", idSession)
                .query((l, i) -> new Ligne(l.getLong("id_session"), l.getLong("id_enseignant"), l.getString("titre"),
                        l.getInt("position_courante"), l.getBoolean("ouverte")))
                .optional()
                .map(s -> new SeanceAClasser(s.idSession(), s.idEnseignant(), s.titre(), s.position(), s.ouverte(),
                        questions(s.idSession())));
    }

    private List<Long> questions(Long idSession) {
        return jdbc.sql("""
                        SELECT p.id_question
                          FROM session_quiz s
                          JOIN page_inseree p ON p.id_version = s.id_version
                          JOIN question q ON q.id_question = p.id_question AND q.id_quiz = s.id_quiz
                         WHERE s.id_session = :idSession
                         ORDER BY p.numero_page, p.ordre
                        """)
                .param("idSession", idSession)
                .query(Long.class)
                .list();
    }

    @Override
    public List<ScoreAClasser> scores(Long idSession, Long idQuestionOuverte, Long idQuestionDerniereCloture) {
        // Une réponse au plus par participant et par question : les agrégats filtrés lisent cette seule ligne.
        return jdbc.sql("""
                        SELECT p.id_participant, p.pseudonyme, p.score_total, p.date_entree,
                               COALESCE(SUM(r.temps_reponse_ms), 0) AS temps_total,
                               COALESCE(SUM(r.points_finaux) FILTER (WHERE r.id_question = :ouverte), 0)
                                   AS points_ouverte,
                               COALESCE(SUM(r.temps_reponse_ms) FILTER (WHERE r.id_question = :ouverte), 0)
                                   AS temps_ouverte,
                               COUNT(r.id_reponse) FILTER (WHERE r.id_question = :close) AS a_repondu,
                               COALESCE(SUM(r.points_finaux) FILTER (WHERE r.id_question = :close), 0) AS points_close,
                               COALESCE(SUM(r.temps_reponse_ms) FILTER (WHERE r.id_question = :close), 0) AS temps_close
                          FROM participant p
                          LEFT JOIN reponse r ON r.id_participant = p.id_participant
                         WHERE p.id_session = :idSession
                         GROUP BY p.id_participant
                         ORDER BY p.id_participant
                        """)
                .param("idSession", idSession)
                .param("ouverte", idQuestionOuverte == null ? AUCUNE : idQuestionOuverte)
                .param("close", idQuestionDerniereCloture == null ? AUCUNE : idQuestionDerniereCloture)
                .query((l, i) -> new ScoreAClasser(l.getLong("id_participant"), l.getString("pseudonyme"),
                        l.getInt("score_total"), l.getLong("temps_total"),
                        l.getTimestamp("date_entree").toLocalDateTime(), l.getInt("points_ouverte"),
                        l.getLong("temps_ouverte"), l.getInt("a_repondu") > 0, l.getInt("points_close"),
                        l.getLong("temps_close")))
                .list();
    }
}

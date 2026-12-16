package fr.iutmontreuil.quizzard.features.resultat.infrastructure.persistance;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.resultat.application.dto.ScoreModifie;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ParticipantScoreRepository;

/**
 * Score total des participants (UC16) : une seule requête recalcule la somme des points finaux et ne modifie que
 * les scores qui changent ; l'ancien score est lu dans la même requête.
 */
@Repository
class PostgresParticipantScoreRepository implements ParticipantScoreRepository {

    private final JdbcClient jdbc;

    PostgresParticipantScoreRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ScoreModifie> recalculerScores(Long idSession) {
        return jdbc.sql("""
                        WITH calcul AS (
                            SELECT p.id_participant, p.score_total AS ancien,
                                   COALESCE(sum(r.points_finaux), 0) AS nouveau
                              FROM participant p
                              LEFT JOIN reponse r ON r.id_participant = p.id_participant
                             WHERE p.id_session = :idSession
                             GROUP BY p.id_participant, p.score_total
                        ), modifies AS (
                            UPDATE participant p
                               SET score_total = c.nouveau
                              FROM calcul c
                             WHERE p.id_participant = c.id_participant AND p.score_total <> c.nouveau
                            RETURNING p.id_participant, p.pseudonyme, c.ancien, p.score_total
                        )
                        SELECT * FROM modifies ORDER BY id_participant
                        """)
                .param("idSession", idSession)
                .query((l, i) -> new ScoreModifie(l.getLong("id_participant"), l.getString("pseudonyme"),
                        l.getInt("ancien"), l.getInt("score_total")))
                .list();
    }
}

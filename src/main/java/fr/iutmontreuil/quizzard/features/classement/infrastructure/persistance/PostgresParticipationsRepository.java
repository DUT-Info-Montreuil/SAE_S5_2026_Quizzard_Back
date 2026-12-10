package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.util.Collection;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipationsRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.Participation;

/**
 * Participants des séances closes, lus en SQL dans les tables de la séance (la feature classement n'importe jamais
 * l'infrastructure de la feature seance). {@code score_total} d'une séance close est définitif, corrections des
 * réponses libres (UC16) comprises. Une séance purgée (RGPD) disparaît d'elle-même du classement.
 */
@Repository
class PostgresParticipationsRepository implements ParticipationsRepository {

    private final JdbcClient jdbc;

    PostgresParticipationsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Participation> seancesCloses(Collection<Long> idQuiz) {
        if (idQuiz.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT s.id_quiz, s.id_session, p.identifiant_ldap, p.pseudonyme, p.score_total,
                               p.date_entree, COALESCE(SUM(r.temps_reponse_ms), 0) AS temps
                          FROM session_quiz s
                          JOIN participant p ON p.id_session = s.id_session
                          LEFT JOIN reponse r ON r.id_participant = p.id_participant
                         WHERE s.etat = 'CLOTUREE' AND s.id_quiz IN (:quiz)
                         GROUP BY s.id_quiz, s.id_session, p.id_participant
                         ORDER BY p.id_participant
                        """)
                .param("quiz", List.copyOf(idQuiz))
                .query((l, i) -> new Participation(l.getLong("id_quiz"), l.getLong("id_session"),
                        l.getString("identifiant_ldap"), l.getString("pseudonyme"), l.getInt("score_total"),
                        l.getLong("temps"), l.getTimestamp("date_entree").toLocalDateTime()))
                .list();
    }
}

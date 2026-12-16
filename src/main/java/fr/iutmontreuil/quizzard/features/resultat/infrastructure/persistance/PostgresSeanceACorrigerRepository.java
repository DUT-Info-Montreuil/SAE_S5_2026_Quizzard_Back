package fr.iutmontreuil.quizzard.features.resultat.infrastructure.persistance;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.resultat.application.port.SeanceACorrigerRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceACorriger;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/**
 * Séance à corriger (UC16), lue en SQL dans les tables de la séance : la feature {@code resultat} n'importe jamais
 * l'infrastructure de la feature {@code seance}. L'enseignant est celui du cours du quiz joué.
 */
@Repository
class PostgresSeanceACorrigerRepository implements SeanceACorrigerRepository {

    private static final String SELECT = """
            SELECT s.id_session, s.etat, c.id_enseignant
              FROM session_quiz s
              JOIN quiz z ON z.id_quiz = s.id_quiz
              JOIN cours c ON c.id_cours = z.id_cours
             WHERE s.id_session = :idSession
            """;

    private final JdbcClient jdbc;

    PostgresSeanceACorrigerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<SeanceACorriger> trouverPourCorrection(Long idSession) {
        return lire(SELECT + " FOR UPDATE OF s", idSession);
    }

    @Override
    public Optional<SeanceACorriger> trouverPourLecture(Long idSession) {
        return lire(SELECT, idSession);
    }

    private Optional<SeanceACorriger> lire(String sql, Long idSession) {
        return jdbc.sql(sql)
                .param("idSession", idSession)
                .query((l, i) -> new SeanceACorriger(l.getLong("id_session"), l.getLong("id_enseignant"),
                        EtatSession.valueOf(l.getString("etat"))))
                .optional();
    }
}

package fr.iutmontreuil.quizzard.features.seance.infrastructure.persistance;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.seance.application.port.GrainesDeMelange;

/** Graine tirée au hasard par la base à l'insertion dans {@code seance_question} (migration V7). */
@Repository
class PostgresGrainesDeMelange implements GrainesDeMelange {

    private final JdbcClient jdbc;

    PostgresGrainesDeMelange(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @throws IllegalStateException question absente de la séance : elle n'a pas été figée au lancement */
    @Override
    public long graine(Long idSession, Long idQuestion) {
        return jdbc.sql("""
                        SELECT graine_melange FROM seance_question
                         WHERE id_session = :idSession AND id_question = :idQuestion
                        """)
                .param("idSession", idSession)
                .param("idQuestion", idQuestion)
                .query(Long.class)
                .optional()
                .orElseThrow(() -> new IllegalStateException("Question absente de la séance."));
    }
}

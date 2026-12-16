package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ParticipantConnecte;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipantSeanceRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/**
 * Participant retrouvé par l'empreinte de son jeton (PARTICIPANT.jeton_reconnexion), lu en SQL dans les tables de la
 * séance : la feature {@code classement} n'importe jamais l'infrastructure de la feature {@code seance}. Un jeton
 * remplacé par une nouvelle connexion n'a plus d'empreinte en base : il est inconnu.
 */
@Repository
class PostgresParticipantSeanceRepository implements ParticipantSeanceRepository {

    private final JdbcClient jdbc;

    PostgresParticipantSeanceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ParticipantConnecte> trouverParJeton(String codeAcces, String empreinteJeton) {
        return jdbc.sql("""
                        SELECT p.id_participant, s.id_session, s.etat
                          FROM participant p
                          JOIN session_quiz s ON s.id_session = p.id_session
                         WHERE p.jeton_reconnexion = :empreinte AND s.code_acces = :codeAcces
                        """)
                .param("empreinte", empreinteJeton)
                .param("codeAcces", codeAcces)
                .query((l, i) -> new ParticipantConnecte(l.getLong("id_participant"), l.getLong("id_session"),
                        EtatSession.valueOf(l.getString("etat"))))
                .optional();
    }

    @Override
    public boolean existeSeance(String codeAcces) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_quiz WHERE code_acces = :codeAcces)")
                .param("codeAcces", codeAcces)
                .query(Boolean.class)
                .single();
    }

    @Override
    public Optional<EtatSession> etat(Long idSession) {
        return jdbc.sql("SELECT etat FROM session_quiz WHERE id_session = :idSession")
                .param("idSession", idSession)
                .query(String.class)
                .optional()
                .map(EtatSession::valueOf);
    }
}

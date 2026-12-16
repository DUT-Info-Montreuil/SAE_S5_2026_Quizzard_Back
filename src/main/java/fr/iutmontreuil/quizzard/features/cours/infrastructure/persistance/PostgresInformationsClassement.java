package fr.iutmontreuil.quizzard.features.cours.infrastructure.persistance;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.cours.application.dto.InfosClassement;
import fr.iutmontreuil.quizzard.features.cours.application.port.InformationsClassement;

/**
 * Lecture seule de la table {@code classement}, filtrée sur l'enseignant (UC11) : la feature cours n'importe jamais
 * l'infrastructure de la feature classement.
 */
@Repository
class PostgresInformationsClassement implements InformationsClassement {

    private final JdbcClient jdbc;

    PostgresInformationsClassement(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<InfosClassement> trouverDeLEnseignant(Long idClassement, Long idEnseignant) {
        return jdbc.sql("""
                        SELECT id_classement, nom FROM classement
                         WHERE id_classement = :idClassement AND id_enseignant = :idEnseignant
                        """)
                .param("idClassement", idClassement).param("idEnseignant", idEnseignant)
                .query((l, i) -> new InfosClassement(l.getLong("id_classement"), l.getString("nom")))
                .optional();
    }
}

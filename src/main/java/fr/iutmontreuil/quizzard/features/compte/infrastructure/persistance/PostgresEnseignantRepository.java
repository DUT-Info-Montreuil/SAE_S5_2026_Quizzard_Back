package fr.iutmontreuil.quizzard.features.compte.infrastructure.persistance;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.compte.application.port.EnseignantRepository;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;

@Repository
class PostgresEnseignantRepository implements EnseignantRepository {

    private final JdbcClient jdbc;

    PostgresEnseignantRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Enseignant> trouverParIdentifiant(String identifiant) {
        return jdbc.sql("""
                        SELECT id_enseignant, identifiant_ldap AS identifiant, nom, prenom, role
                          FROM enseignant WHERE identifiant_ldap = :identifiant
                        """)
                .param("identifiant", identifiant)
                .query(Enseignant.class)
                .optional();
    }
}

package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;

/** Classements lus en SQL : le nombre de cours est celui des cours distincts des quiz reliés. */
@Repository
class PostgresClassementRepository implements ClassementRepository {

    private final JdbcClient jdbc;

    PostgresClassementRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ClassementResume> listerParEnseignant(Long idEnseignant) {
        return jdbc.sql("""
                        SELECT c.id_classement, c.nom,
                               COUNT(z.id_quiz)            AS nombre_quiz,
                               COUNT(DISTINCT z.id_cours)  AS nombre_cours
                          FROM classement c
                          LEFT JOIN classement_quiz cq ON cq.id_classement = c.id_classement
                          LEFT JOIN quiz z ON z.id_quiz = cq.id_quiz
                         WHERE c.id_enseignant = :idEnseignant
                         GROUP BY c.id_classement, c.nom
                         ORDER BY c.nom, c.id_classement
                        """)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new ClassementResume(l.getLong("id_classement"), l.getString("nom"),
                        l.getInt("nombre_quiz"), l.getInt("nombre_cours")))
                .list();
    }
}

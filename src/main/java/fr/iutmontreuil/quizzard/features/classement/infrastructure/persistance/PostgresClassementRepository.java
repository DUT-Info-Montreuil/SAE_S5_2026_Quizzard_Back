package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.NomClassementDejaUtiliseException;

/**
 * Tables {@code classement} et {@code classement_quiz} en SQL. La contrainte {@code uq_classement_nom} protège le
 * nom contre deux enregistrements simultanés : sa violation devient {@link NomClassementDejaUtiliseException}.
 */
@Repository
class PostgresClassementRepository implements ClassementRepository {

    /** Identifiant d'aucun classement, pour ne rien exclure. */
    private static final long AUCUN = 0L;

    private final JdbcClient jdbc;

    PostgresClassementRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ClassementResume> listerDeLEnseignant(Long idEnseignant) {
        return jdbc.sql("""
                        SELECT c.id_classement, c.nom, COUNT(cq.id_quiz) AS nombre_quiz,
                               COUNT(DISTINCT z.id_cours) AS nombre_cours
                          FROM classement c
                          LEFT JOIN classement_quiz cq ON cq.id_classement = c.id_classement
                          LEFT JOIN quiz z ON z.id_quiz = cq.id_quiz
                         WHERE c.id_enseignant = :idEnseignant
                         GROUP BY c.id_classement, c.nom
                         ORDER BY lower(c.nom), c.id_classement
                        """)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new ClassementResume(l.getLong("id_classement"), l.getString("nom"),
                        l.getInt("nombre_quiz"), l.getInt("nombre_cours")))
                .list();
    }

    @Override
    public Optional<Classement> trouverDeLEnseignant(Long idClassement, Long idEnseignant) {
        return trouver(idClassement, idEnseignant, "");
    }

    @Override
    public Optional<Classement> trouverPourModification(Long idClassement, Long idEnseignant) {
        return trouver(idClassement, idEnseignant, " FOR UPDATE");
    }

    private Optional<Classement> trouver(Long idClassement, Long idEnseignant, String verrou) {
        record Ligne(Long idClassement, String nom, Long idEnseignant) {
        }
        return jdbc.sql("""
                        SELECT id_classement, nom, id_enseignant FROM classement
                         WHERE id_classement = :idClassement AND id_enseignant = :idEnseignant
                        """ + verrou)
                .param("idClassement", idClassement).param("idEnseignant", idEnseignant)
                .query((l, i) -> new Ligne(l.getLong("id_classement"), l.getString("nom"),
                        l.getLong("id_enseignant")))
                .optional()
                .map(c -> Classement.existant(c.idClassement(), c.idEnseignant(), c.nom(),
                        quizRelies(c.idClassement())));
    }

    private List<Long> quizRelies(Long idClassement) {
        return jdbc.sql("SELECT id_quiz FROM classement_quiz WHERE id_classement = :id ORDER BY id_quiz")
                .param("id", idClassement)
                .query(Long.class)
                .list();
    }

    @Override
    public boolean nomDejaUtilise(Long idEnseignant, String nom, Long idClassementExclu) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM classement
                                        WHERE id_enseignant = :idEnseignant AND lower(nom) = lower(:nom)
                                          AND id_classement <> :exclu)
                        """)
                .param("idEnseignant", idEnseignant).param("nom", nom)
                .param("exclu", idClassementExclu == null ? AUCUN : idClassementExclu)
                .query(Boolean.class)
                .single();
    }

    @Override
    public void creer(Classement classement) {
        Long id;
        try {
            id = jdbc.sql("""
                            INSERT INTO classement (nom, id_enseignant) VALUES (:nom, :idEnseignant)
                            RETURNING id_classement
                            """)
                    .param("nom", classement.nom()).param("idEnseignant", classement.idEnseignant())
                    .query(Long.class)
                    .single();
        } catch (DuplicateKeyException e) {
            throw new NomClassementDejaUtiliseException();
        }
        classement.identifier(id);
        relier(id, classement.idQuiz());
    }

    @Override
    public void mettreAJour(Classement classement) {
        try {
            jdbc.sql("UPDATE classement SET nom = :nom WHERE id_classement = :id")
                    .param("nom", classement.nom()).param("id", classement.idClassement())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new NomClassementDejaUtiliseException();
        }
        // Au moins un quiz relié (invariant du domaine) : la liste de NOT IN n'est jamais vide.
        jdbc.sql("DELETE FROM classement_quiz WHERE id_classement = :id AND id_quiz NOT IN (:quiz)")
                .param("id", classement.idClassement()).param("quiz", List.copyOf(classement.idQuiz()))
                .update();
        relier(classement.idClassement(), classement.idQuiz());
    }

    private void relier(Long idClassement, Iterable<Long> idQuiz) {
        for (Long quiz : idQuiz) {
            jdbc.sql("""
                            INSERT INTO classement_quiz (id_classement, id_quiz) VALUES (:id, :quiz)
                            ON CONFLICT DO NOTHING
                            """)
                    .param("id", idClassement).param("quiz", quiz)
                    .update();
        }
    }

    @Override
    public void supprimer(Long idClassement) {
        jdbc.sql("DELETE FROM classement_quiz WHERE id_classement = :id").param("id", idClassement).update();
        jdbc.sql("DELETE FROM classement WHERE id_classement = :id").param("id", idClassement).update();
    }
}

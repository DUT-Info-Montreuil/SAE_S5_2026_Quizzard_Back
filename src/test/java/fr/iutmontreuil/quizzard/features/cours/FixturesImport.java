package fr.iutmontreuil.quizzard.features.cours;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Enseignants de test, que l'application ne sait pas encore créer, et leurs cours. {@link #nettoyer()} supprime les
 * enseignants créés, avec leurs cours, versions, pages, quiz, séances et classements.
 */
public class FixturesImport {

    /** Un enseignant et son identifiant de connexion. */
    public record Enseignant(Long id, String identifiant) {
    }

    private final JdbcClient jdbc;
    private final List<Long> enseignants = new ArrayList<>();

    public FixturesImport(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Enseignant creerEnseignant() {
        return creerEnseignant("ens-" + UUID.randomUUID());
    }

    public Enseignant creerEnseignant(String identifiant) {
        Long id = jdbc.sql("""
                        INSERT INTO enseignant (identifiant_ldap, nom, prenom, origine_compte, role, date_creation)
                        VALUES (:identifiant, 'Nom', 'Prenom', 'LDAP', 'ENSEIGNANT', :maintenant)
                        RETURNING id_enseignant
                        """)
                .param("identifiant", identifiant)
                .param("maintenant", LocalDateTime.now())
                .query(Long.class).single();
        enseignants.add(id);
        return new Enseignant(id, identifiant);
    }

    public int nombreDeCours(Enseignant enseignant) {
        return jdbc.sql("SELECT count(*) FROM cours WHERE id_enseignant = :id").param("id", enseignant.id())
                .query(Integer.class).single();
    }

    /** Un cours non archivé sans version : {@link #ajouterVersion} lui en donne une. */
    public Long creerCours(Enseignant enseignant, String titre, LocalDateTime dateModification) {
        return jdbc.sql("""
                        INSERT INTO cours (titre, date_creation, date_modification, id_enseignant)
                        VALUES (:titre, :date, :date, :enseignant)
                        RETURNING id_cours
                        """)
                .param("titre", titre)
                .param("date", dateModification)
                .param("enseignant", enseignant.id())
                .query(Long.class).single();
    }

    /** Une version d'un cours, sans fichier sur le disque. */
    public Long ajouterVersion(Long idCours, int numero, int nbPages) {
        return jdbc.sql("""
                        INSERT INTO version_cours (numero, nom_fichier, chemin_stockage, taille_octets, nb_pages,
                                                   empreinte, date_import, id_cours)
                        VALUES (:numero, 'cours.pdf', :chemin, 1, :nbPages, :empreinte, :maintenant, :idCours)
                        RETURNING id_version
                        """)
                .param("numero", numero)
                .param("chemin", "cours/" + UUID.randomUUID() + ".pdf")
                .param("nbPages", nbPages)
                .param("empreinte", "a".repeat(64))
                .param("maintenant", LocalDateTime.now())
                .param("idCours", idCours)
                .query(Long.class).single();
    }

    public Long ajouterQuiz(Long idCours, boolean archive) {
        return jdbc.sql("""
                        INSERT INTO quiz (titre, duree_par_defaut_sec, affichage_cours, archive, id_cours)
                        VALUES ('Quiz', 20, 'PROJETE_SEUL', :archive, :idCours)
                        RETURNING id_quiz
                        """)
                .param("archive", archive)
                .param("idCours", idCours)
                .query(Long.class).single();
    }

    /** Question vierge du quiz et sa page, insérée après la page {@code numeroPage} de la version ; renvoie la page. */
    public Long ajouterPageQuiz(Long idQuiz, Long idVersion, int numeroPage) {
        Long idQuestion = jdbc.sql("""
                        INSERT INTO question (type, enonce, points_max, decroissance_temps, points_partiels,
                                              verrouillee, archivee, id_quiz)
                        VALUES ('QCM', '', 1000, TRUE, FALSE, FALSE, FALSE, :idQuiz)
                        RETURNING id_question
                        """)
                .param("idQuiz", idQuiz)
                .query(Long.class).single();
        return jdbc.sql("""
                        INSERT INTO page_inseree (numero_page, ordre, valide, id_version, id_question)
                        VALUES (:numeroPage, 0, TRUE, :idVersion, :idQuestion)
                        RETURNING id_page
                        """)
                .param("numeroPage", numeroPage)
                .param("idVersion", idVersion)
                .param("idQuestion", idQuestion)
                .query(Long.class).single();
    }

    public void archiver(Long idCours) {
        jdbc.sql("UPDATE cours SET archive = TRUE WHERE id_cours = :id").param("id", idCours).update();
    }

    public void nettoyer() {
        for (Long id : enseignants) {
            for (String sql : List.of(
                    "DELETE FROM session_quiz WHERE id_quiz IN (SELECT id_quiz FROM quiz JOIN cours USING (id_cours) "
                            + "WHERE id_enseignant = :id)",
                    "DELETE FROM page_inseree WHERE id_version IN (SELECT id_version FROM version_cours "
                            + "JOIN cours USING (id_cours) WHERE id_enseignant = :id)",
                    "DELETE FROM ecran_intermediaire WHERE id_question IN (SELECT id_question FROM question "
                            + "JOIN quiz USING (id_quiz) JOIN cours USING (id_cours) WHERE id_enseignant = :id)",
                    "DELETE FROM question WHERE id_quiz IN (SELECT id_quiz FROM quiz JOIN cours USING (id_cours) "
                            + "WHERE id_enseignant = :id)",
                    "DELETE FROM classement WHERE id_enseignant = :id")) {
                jdbc.sql(sql).param("id", id).update();
            }
            jdbc.sql("DELETE FROM quiz WHERE id_cours IN "
                    + "(SELECT id_cours FROM cours WHERE id_enseignant = :id)").param("id", id).update();
            jdbc.sql("DELETE FROM version_cours WHERE id_cours IN "
                    + "(SELECT id_cours FROM cours WHERE id_enseignant = :id)").param("id", id).update();
            jdbc.sql("DELETE FROM cours WHERE id_enseignant = :id").param("id", id).update();
            jdbc.sql("DELETE FROM enseignant WHERE id_enseignant = :id").param("id", id).update();
        }
        enseignants.clear();
    }
}

package fr.iutmontreuil.quizzard.features.classement.infrastructure.persistance;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.classement.application.port.PagesClassement;

/**
 * Retrait des pages d'un classement supprimé, en SQL sur {@code page_inseree} et {@code cours} : la feature
 * classement n'importe jamais l'infrastructure de la feature cours. Le resserrement des rangs suit la même règle que
 * le retrait d'une page (UC3) ; {@code uq_page_inseree_position} est vérifiée en fin de transaction (V2).
 */
@Repository
class PostgresPagesClassement implements PagesClassement {

    private final JdbcClient jdbc;

    PostgresPagesClassement(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int retirerToutes(Long idClassement, LocalDateTime maintenant) {
        List<Long> versions = jdbc.sql("SELECT DISTINCT id_version FROM page_inseree WHERE id_classement = :id")
                .param("id", idClassement)
                .query(Long.class)
                .list();
        if (versions.isEmpty()) {
            return 0;
        }
        List<Long> cours = jdbc.sql("SELECT DISTINCT id_cours FROM version_cours WHERE id_version IN (:versions)")
                .param("versions", versions)
                .query(Long.class)
                .list();

        int retirees = jdbc.sql("DELETE FROM page_inseree WHERE id_classement = :id")
                .param("id", idClassement)
                .update();
        jdbc.sql("""
                        UPDATE page_inseree p SET ordre = r.rang - 1
                          FROM (SELECT id_page,
                                       row_number() OVER (PARTITION BY id_version, numero_page
                                                          ORDER BY ordre, id_page) AS rang
                                  FROM page_inseree
                                 WHERE id_version IN (:versions)) r
                         WHERE p.id_page = r.id_page AND p.ordre <> r.rang - 1
                        """)
                .param("versions", versions)
                .update();
        jdbc.sql("UPDATE cours SET date_modification = :maintenant WHERE id_cours IN (:cours)")
                .param("maintenant", Timestamp.valueOf(maintenant)).param("cours", cours)
                .update();
        return retirees;
    }
}

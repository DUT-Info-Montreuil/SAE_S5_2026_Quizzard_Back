package fr.iutmontreuil.quizzard.features.administration.infrastructure.persistance;

import java.time.Clock;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.administration.application.port.JournalAdministration;
import fr.iutmontreuil.quizzard.features.administration.domain.ActionAdministration;
import fr.iutmontreuil.quizzard.features.administration.domain.TypeAction;

/**
 * Actions d'administration relues dans {@code journal_evenement}. Le journal ne garde que des identifiants
 * ({@code cible}, et {@code type} dans {@code details}) : le titre est relu dans {@code cours} ou {@code quiz}, et un
 * contenu supprimé devient « Cours n° 12 ». Les actions autres que {@code stockage_consulte} sont écrites par l'UC20.
 */
@Repository
class PostgresJournalAdministration implements JournalAdministration {

    private final JdbcClient jdbc;
    private final Clock horloge;

    PostgresJournalAdministration(JdbcClient jdbc, Clock horloge) {
        this.jdbc = jdbc;
        this.horloge = horloge;
    }

    @Override
    public List<ActionAdministration> dernieres(int nombre) {
        // MATERIALIZED : details n'est lu comme du JSON que pour les actions retenues.
        return jdbc.sql("""
                        WITH derniere AS MATERIALIZED (
                            SELECT id_evenement, date_heure, type_action, cible, details
                              FROM journal_evenement
                             WHERE type_action IN ('stockage_consulte', 'contenu_archive', 'contenu_supprime',
                                                   'orphelin_supprime', 'fichiers_supprimes')
                             ORDER BY date_heure DESC, id_evenement DESC
                             LIMIT :nombre
                        ), action AS MATERIALIZED (
                            SELECT d.*, d.details::jsonb AS champs FROM derniere d
                        )
                        SELECT a.date_heure, a.type_action,
                               (a.champs ->> 'espaceLibere')::BIGINT AS espace_libere,
                               (a.champs ->> 'nombreSeances')::INT AS nombre_seances,
                               CASE a.champs ->> 'type'
                                   WHEN 'COURS' THEN COALESCE(c.titre, 'Cours n° ' || a.cible)
                                   WHEN 'QUIZ' THEN COALESCE(z.titre, 'Quiz n° ' || a.cible)
                                   ELSE a.cible
                               END AS nom
                          FROM action a
                          LEFT JOIN cours c ON a.champs ->> 'type' = 'COURS' AND c.id_cours::TEXT = a.cible
                          LEFT JOIN quiz z ON a.champs ->> 'type' = 'QUIZ' AND z.id_quiz::TEXT = a.cible
                         ORDER BY a.date_heure DESC, a.id_evenement DESC
                        """)
                .param("nombre", nombre)
                .query((l, i) -> new ActionAdministration(
                        l.getTimestamp("date_heure").toLocalDateTime().atZone(horloge.getZone()).toInstant(),
                        action(l.getString("type_action")), l.getString("nom"),
                        l.getObject("espace_libere", Long.class), l.getObject("nombre_seances", Integer.class)))
                .list();
    }

    private static TypeAction action(String typeAction) {
        return switch (typeAction) {
            case "stockage_consulte" -> TypeAction.CONSULTATION;
            case "contenu_archive" -> TypeAction.ARCHIVAGE;
            case "contenu_supprime", "orphelin_supprime" -> TypeAction.SUPPRESSION;
            case "fichiers_supprimes" -> TypeAction.SUPPRESSION_FICHIERS;
            default -> throw new IllegalStateException("action d'administration inattendue : " + typeAction);
        };
    }
}

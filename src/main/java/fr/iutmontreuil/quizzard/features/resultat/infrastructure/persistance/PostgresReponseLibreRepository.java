package fr.iutmontreuil.quizzard.features.resultat.infrastructure.persistance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.resultat.application.port.ReponseLibreRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.GroupeReponses;
import fr.iutmontreuil.quizzard.features.resultat.domain.ReponseACorriger;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.features.seance.domain.TexteReponse;

/**
 * Réponses libres d'une question dans une séance (UC16), en SQL. Le regroupement se fait en Java, avec la même
 * normalisation que la correspondance par motifs pendant la séance ({@link TexteReponse#normaliser}).
 */
@Repository
class PostgresReponseLibreRepository implements ReponseLibreRepository {

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate lots;

    PostgresReponseLibreRepository(JdbcClient jdbc, NamedParameterJdbcTemplate lots) {
        this.jdbc = jdbc;
        this.lots = lots;
    }

    /** Ligne de la table {@code reponse}, avec le texte tel que saisi. */
    private record Ligne(String texte, ReponseACorriger reponse) {
    }

    @Override
    public List<GroupeReponses> trouverGroupes(Long idSession, Long idQuestion) {
        List<Ligne> lignes = jdbc.sql("""
                        SELECT r.id_reponse, r.id_participant, r.texte_libre, r.temps_reponse_ms, r.points_finaux,
                               r.statut_correction, r.id_correction
                          FROM reponse r
                          JOIN participant p ON p.id_participant = r.id_participant
                         WHERE p.id_session = :idSession AND r.id_question = :idQuestion
                           AND r.texte_libre IS NOT NULL
                         ORDER BY r.id_reponse
                        """)
                .param("idSession", idSession)
                .param("idQuestion", idQuestion)
                .query((l, i) -> {
                    String texte = l.getString("texte_libre");
                    return new Ligne(texte, new ReponseACorriger(l.getLong("id_reponse"), l.getLong("id_participant"),
                            TexteReponse.normaliser(texte), l.getLong("temps_reponse_ms"), l.getInt("points_finaux"),
                            StatutCorrection.valueOf(l.getString("statut_correction")),
                            l.getObject("id_correction", Long.class)));
                })
                .list();

        // Exemple affiché : le premier texte reçu du groupe.
        Map<String, String> exemples = new LinkedHashMap<>();
        Map<String, List<ReponseACorriger>> parTexte = new LinkedHashMap<>();
        for (Ligne ligne : lignes) {
            String normalise = ligne.reponse().texteNormalise();
            exemples.putIfAbsent(normalise, ligne.texte());
            parTexte.computeIfAbsent(normalise, t -> new ArrayList<>()).add(ligne.reponse());
        }
        return parTexte.entrySet().stream()
                .map(e -> new GroupeReponses(e.getKey(), exemples.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingInt(GroupeReponses::nbReponses).reversed()
                        .thenComparing(GroupeReponses::texteNormalise))
                .toList();
    }

    @Override
    public void mettreAJour(List<ReponseACorriger> reponses) {
        if (reponses.isEmpty()) {
            return;
        }
        SqlParameterSource[] parametres = reponses.stream()
                .map(r -> new MapSqlParameterSource()
                        .addValue("statut", r.statut().name())
                        .addValue("points", r.pointsFinaux())
                        .addValue("idCorrection", r.idCorrection())
                        .addValue("idReponse", r.idReponse()))
                .toArray(SqlParameterSource[]::new);
        lots.batchUpdate("""
                UPDATE reponse
                   SET statut_correction = :statut, points_finaux = :points, id_correction = :idCorrection
                 WHERE id_reponse = :idReponse
                """, parametres);
    }
}

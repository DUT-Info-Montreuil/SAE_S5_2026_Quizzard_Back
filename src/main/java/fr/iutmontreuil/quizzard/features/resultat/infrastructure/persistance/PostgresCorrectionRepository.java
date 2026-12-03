package fr.iutmontreuil.quizzard.features.resultat.infrastructure.persistance;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.resultat.application.port.CorrectionRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.Correction;

/**
 * Décisions de l'enseignant (UC16). Écriture « insérer ou mettre à jour » sur la contrainte
 * {@code uq_correction_texte} : une nouvelle décision remplace celle du groupe, l'identifiant est conservé.
 */
@Repository
class PostgresCorrectionRepository implements CorrectionRepository {

    private final JdbcClient jdbc;

    PostgresCorrectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Correction> enregistrer(List<Correction> corrections) {
        return corrections.stream().map(this::enregistrer).toList();
    }

    private Correction enregistrer(Correction c) {
        Long id = jdbc.sql("""
                        INSERT INTO correction (texte_normalise, decision, date_decision, id_enseignant, id_session,
                                                id_question)
                        VALUES (:texte, :decision, :date, :idEnseignant, :idSession, :idQuestion)
                        ON CONFLICT (id_session, id_question, texte_normalise) DO UPDATE
                           SET decision = EXCLUDED.decision, date_decision = EXCLUDED.date_decision,
                               id_enseignant = EXCLUDED.id_enseignant
                        RETURNING id_correction
                        """)
                .param("texte", c.texteNormalise())
                .param("decision", c.decision().name())
                .param("date", c.dateDecision())
                .param("idEnseignant", c.idEnseignant())
                .param("idSession", c.idSession())
                .param("idQuestion", c.idQuestion())
                .query(Long.class)
                .single();
        return c.avecId(id);
    }
}

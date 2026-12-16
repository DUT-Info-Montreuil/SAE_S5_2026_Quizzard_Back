package fr.iutmontreuil.quizzard.features.resultat.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC16 de bout en bout sur PostgreSQL (sécurité fermée) : lecture des groupes, test d'un motif et « Enregistrer et
 * recalculer ». La connexion (UC1) n'existe pas encore : l'enseignant connecté est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/resultat/reponses-a-corriger.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
@ExtendWith(OutputCaptureExtension.class)
class CorrigerReponsesLibresWebTest {

    private static final String VALIDER_ANNUAIRE_REFUSER_LDAP = """
            {"decisions": [{"texteNormalise": "annuaire ldap", "decision": "VALIDEE"},
                           {"texteNormalise": "ldap", "decision": "REFUSEE"}]}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions corriger(long idSession, long idQuestion, String corps) throws Exception {
        return mvc.perform(put("/api/sessions/" + idSession + "/questions/" + idQuestion + "/corrections")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private ResultActions lire(long idSession, long idQuestion) throws Exception {
        return mvc.perform(get("/api/sessions/" + idSession + "/questions/" + idQuestion + "/reponses-libres"));
    }

    private ResultActions tester(long idSession, long idQuestion, String corps) throws Exception {
        return mvc.perform(post("/api/sessions/" + idSession + "/questions/" + idQuestion + "/motifs/test")
                .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    /** {@code statut|pointsCalcules|pointsFinaux|lié à une correction} d'une réponse. */
    private String reponse(long idReponse) {
        return jdbc.sql("""
                        SELECT statut_correction || '|' || points_calcules || '|' || points_finaux || '|'
                               || (id_correction IS NOT NULL)
                          FROM reponse WHERE id_reponse = :id
                        """).param("id", idReponse).query(String.class).single();
    }

    private Map<Long, Integer> scores() {
        return jdbc.sql("SELECT id_participant, score_total FROM participant ORDER BY id_participant")
                .query((l, i) -> Map.entry(l.getLong(1), l.getInt(2))).list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private long nombre(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    @Test
    void la_lecture_renvoie_l_enonce_les_motifs_et_les_groupes_de_la_seance() throws Exception {
        lire(4000, 4000)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.idSession").value(4000))
                .andExpect(jsonPath("$.idQuestion").value(4000))
                .andExpect(jsonPath("$.enonce").value("Quel protocole sert à l'annuaire ?"))
                .andExpect(jsonPath("$.motifs", hasSize(2)))
                .andExpect(jsonPath("$.motifs[1].motif").value("ldaps?"))
                .andExpect(jsonPath("$.motifs[1].mode").value("REGEX"))
                // Les plus nombreux d'abord, puis par texte ; la réponse de l'autre séance n'est pas comptée.
                .andExpect(jsonPath("$.groupes", hasSize(3)))
                .andExpect(jsonPath("$.groupes[0].texteNormalise").value("annuaire ldap"))
                .andExpect(jsonPath("$.groupes[0].exemple").value("Annuaire LDAP"))
                .andExpect(jsonPath("$.groupes[0].nbReponses").value(2))
                .andExpect(jsonPath("$.groupes[0].statut").value("A_EXAMINER"))
                .andExpect(jsonPath("$.groupes[0].decision").doesNotExist())
                .andExpect(jsonPath("$.groupes[1].texteNormalise").value("ldap"))
                .andExpect(jsonPath("$.groupes[1].statut").value("ACCEPTEE_PAR_MOTIF"))
                .andExpect(jsonPath("$.groupes[2].texteNormalise").value("smtp"))
                .andExpect(jsonPath("$.groupes[2].nbReponses").value(1))
                .andExpect(jsonPath("$.resteAExaminer").value(3));
    }

    @Test
    void enregistrer_et_recalculer_applique_les_decisions_avec_le_bareme_fige(CapturedOutput logs) throws Exception {
        corriger(4000, 4000, VALIDER_ANNUAIRE_REFUSER_LDAP)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.idSession").value(4000))
                .andExpect(jsonPath("$.idQuestion").value(4000))
                .andExpect(jsonPath("$.nbGroupesCorriges").value(2))
                .andExpect(jsonPath("$.nbReponsesModifiees").value(4))
                .andExpect(jsonPath("$.resteAExaminer").value(1))
                .andExpect(jsonPath("$.participantsModifies", hasSize(4)))
                .andExpect(jsonPath("$.participantsModifies[0].idParticipant").value(4000))
                .andExpect(jsonPath("$.participantsModifies[0].pseudonyme").value("Alice"))
                .andExpect(jsonPath("$.participantsModifies[0].ancienScore").value(1500))
                .andExpect(jsonPath("$.participantsModifies[0].nouveauScore").value(500))
                .andExpect(jsonPath("$.participantsModifies[2].pseudonyme").value("Chloé"))
                .andExpect(jsonPath("$.participantsModifies[2].nouveauScore").value(800));

        // Barème figé : 1 000 points avec décroissance sur 30 s (la question vaut 2 000 points aujourd'hui).
        assertThat(reponse(4002)).isEqualTo("VALIDEE|0|800|true");
        assertThat(reponse(4003)).isEqualTo("VALIDEE|0|950|true");
        // Les points calculés pendant la séance ne changent jamais.
        assertThat(reponse(4000)).isEqualTo("REFUSEE|1000|0|true");
        assertThat(reponse(4001)).isEqualTo("REFUSEE|900|0|true");
        assertThat(reponse(4004)).isEqualTo("A_EXAMINER|0|0|false");
        assertThat(reponse(4006)).isEqualTo("A_EXAMINER|0|0|false");
        assertThat(scores()).containsEntry(4000L, 500).containsEntry(4001L, 0).containsEntry(4002L, 800)
                .containsEntry(4003L, 950).containsEntry(4004L, 0).containsEntry(4005L, 0);

        assertThat(jdbc.sql("""
                        SELECT texte_normalise || '|' || decision || '|' || id_enseignant FROM correction
                         WHERE id_session = 4000 AND id_question = 4000 ORDER BY texte_normalise
                        """).query(String.class).list())
                .containsExactly("annuaire ldap|VALIDEE|4000", "ldap|REFUSEE|4000");

        Map<String, Object> trace = jdbc.sql(
                        "SELECT * FROM journal_evenement WHERE type_action = 'reponses_libres_corrigees'")
                .query().singleRow();
        assertThat(trace).containsEntry("cible", "4000").containsEntry("acteur", "enseignant.test");
        assertThat(String.valueOf(trace.get("details"))).contains("nbParticipantsModifies")
                .doesNotContain("ldap", "Alice", "Chloé");
        assertThat(logs.getOut()).contains("reponses_libres_corrigees")
                .doesNotContain("annuaire ldap", "Annuaire LDAP", "Chloé");
    }

    @Test
    void la_lecture_suivante_montre_les_decisions_et_le_reste_a_examiner() throws Exception {
        corriger(4000, 4000, VALIDER_ANNUAIRE_REFUSER_LDAP).andExpect(status().isOk());

        lire(4000, 4000)
                .andExpect(jsonPath("$.groupes[0].statut").value("VALIDEE"))
                .andExpect(jsonPath("$.groupes[0].decision").value("VALIDEE"))
                .andExpect(jsonPath("$.groupes[1].decision").value("REFUSEE"))
                .andExpect(jsonPath("$.groupes[2].decision").doesNotExist())
                .andExpect(jsonPath("$.resteAExaminer").value(1));
    }

    @Test
    void une_nouvelle_decision_remplace_l_ancienne_et_recalcule_les_points() throws Exception {
        String valider = "{\"decisions\": [{\"texteNormalise\": \"smtp\", \"decision\": \"VALIDEE\"}]}";
        corriger(4000, 4000, valider).andExpect(status().isOk());
        // SMTP en 0 s : 1 000 points.
        assertThat(scores()).containsEntry(4004L, 1000);
        Long idCorrection = jdbc.sql("SELECT id_correction FROM correction WHERE texte_normalise = 'smtp'")
                .query(Long.class).single();

        corriger(4000, 4000, valider.replace("VALIDEE", "REFUSEE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantsModifies[0].ancienScore").value(1000))
                .andExpect(jsonPath("$.participantsModifies[0].nouveauScore").value(0));

        assertThat(jdbc.sql("SELECT id_correction || '|' || decision FROM correction WHERE id_session = 4000")
                .query(String.class).list()).containsExactly(idCorrection + "|REFUSEE");
        assertThat(reponse(4004)).isEqualTo("REFUSEE|0|0|true");

        // Même décision une seconde fois : rien ne change.
        corriger(4000, 4000, valider.replace("VALIDEE", "REFUSEE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nbReponsesModifiees").value(0))
                .andExpect(jsonPath("$.participantsModifies", hasSize(0)));
    }

    @Test
    void une_decision_sur_un_groupe_inconnu_n_ecrit_rien() throws Exception {
        corriger(4000, 4000, """
                {"decisions": [{"texteNormalise": "ldap", "decision": "REFUSEE"},
                               {"texteNormalise": "pop3", "decision": "VALIDEE"}]}
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("GROUPE_INCONNU"))
                .andExpect(jsonPath("$.error").value("Les réponses ont changé : rechargez la page."));

        assertThat(reponse(4000)).isEqualTo("ACCEPTEE_PAR_MOTIF|1000|1000|false");
        assertThat(nombre("SELECT count(*) FROM correction")).isZero();
        assertThat(scores()).containsEntry(4000L, 1500);
    }

    @Test
    void une_seance_inconnue_d_un_autre_ou_non_terminee_est_refusee_en_lecture_comme_en_correction()
            throws Exception {
        String corps = "{\"decisions\": [{\"texteNormalise\": \"ldap\", \"decision\": \"VALIDEE\"}]}";
        corriger(9999, 4000, corps)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEANCE_INTROUVABLE"))
                .andExpect(jsonPath("$.error").value("Cette séance n'existe pas ou a été supprimée."));
        corriger(4002, 4003, corps)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Action non autorisée."));
        corriger(4001, 4000, corps)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEANCE_NON_TERMINEE"))
                .andExpect(jsonPath("$.error").value("La correction se fait après la séance : clôturez-la d'abord."));
        lire(4001, 4000).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_NON_TERMINEE"));
        lire(4002, 4003).andExpect(status().isForbidden());

        assertThat(nombre("SELECT count(*) FROM correction")).isZero();
    }

    @Test
    void une_question_hors_seance_ou_qui_n_est_pas_libre_est_refusee() throws Exception {
        String corps = "{\"decisions\": [{\"texteNormalise\": \"ldap\", \"decision\": \"VALIDEE\"}]}";
        for (long idQuestion : new long[] {4002, 4003, 9999}) {
            corriger(4000, idQuestion, corps)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"))
                    .andExpect(jsonPath("$.error").value("Question introuvable."));
        }
        corriger(4000, 4001, corps)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("QUESTION_NON_LIBRE"))
                .andExpect(jsonPath("$.error").value("Seules les réponses libres se corrigent."));
        lire(4000, 4001).andExpect(status().isUnprocessableContent());
    }

    @Test
    void un_corps_mal_forme_est_refuse_avec_400() throws Exception {
        corriger(4000, 4000, "{\"decisions\": []}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                .andExpect(jsonPath("$.champs.decisions").exists());
        corriger(4000, 4000, "{}").andExpect(status().isBadRequest());
        corriger(4000, 4000, """
                {"decisions": [{"texteNormalise": "ldap", "decision": "VALIDEE"},
                               {"texteNormalise": "ldap", "decision": "REFUSEE"}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));
        corriger(4000, 4000, "{\"decisions\": [{\"texteNormalise\": \"ldap\", \"decision\": \"PEUT_ETRE\"}]}")
                .andExpect(status().isBadRequest());
        corriger(4000, 4000, "{\"decisions\": [{\"texteNormalise\": \"\", \"decision\": \"VALIDEE\"}]}")
                .andExpect(status().isBadRequest());
        String trop = IntStream.range(0, 301)
                .mapToObj(i -> "{\"texteNormalise\": \"t" + i + "\", \"decision\": \"VALIDEE\"}")
                .collect(Collectors.joining(",", "{\"decisions\": [", "]}"));
        corriger(4000, 4000, trop).andExpect(status().isBadRequest());

        assertThat(nombre("SELECT count(*) FROM correction")).isZero();
    }

    @Test
    void un_motif_teste_renvoie_les_groupes_a_examiner_qu_il_accepte_sans_rien_ecrire() throws Exception {
        tester(4000, 4000, "{\"motif\": \"*ldap\", \"mode\": \"SIMPLE\"}")
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.groupesAcceptes", hasSize(1)))
                .andExpect(jsonPath("$.groupesAcceptes[0]").value("annuaire ldap"));
        tester(4000, 4000, "{\"motif\": \"(smtp|pop3)\", \"mode\": \"REGEX\"}")
                .andExpect(jsonPath("$.groupesAcceptes[0]").value("smtp"));

        assertThat(nombre("SELECT count(*) FROM motif WHERE id_question = 4000")).isEqualTo(2);
        assertThat(reponse(4002)).isEqualTo("A_EXAMINER|0|0|false");
    }

    @Test
    void un_motif_trop_long_ou_qui_ne_compile_pas_est_refuse() throws Exception {
        for (String motif : new String[] {"(ldap", "x".repeat(501)}) {
            tester(4000, 4000, "{\"motif\": \"" + motif + "\", \"mode\": \"REGEX\"}")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MOTIF_INVALIDE"))
                    .andExpect(jsonPath("$.champs.motif").exists());
        }
        tester(4000, 4000, "{\"motif\": \"ldap\"}").andExpect(status().isBadRequest());
        tester(4001, 4000, "{\"motif\": \"ldap\", \"mode\": \"SIMPLE\"}").andExpect(status().isConflict());
    }

    @Test
    void sans_connexion_les_routes_repondent_401() throws Exception {
        mvc.perform(get("/api/sessions/4000/questions/4000/reponses-libres").with(anonymous()))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/sessions/4000/questions/4000/corrections").with(csrf()).with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON).content(VALIDER_ANNUAIRE_REFUSER_LDAP))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "inconnu", roles = "ENSEIGNANT")
    void un_utilisateur_qui_n_est_pas_un_enseignant_connu_est_refuse() throws Exception {
        corriger(4000, 4000, VALIDER_ANNUAIRE_REFUSER_LDAP).andExpect(status().isUnauthorized());
    }

    @Test
    void sans_jeton_csrf_la_correction_est_refusee() throws Exception {
        mvc.perform(put("/api/sessions/4000/questions/4000/corrections")
                        .contentType(MediaType.APPLICATION_JSON).content(VALIDER_ANNUAIRE_REFUSER_LDAP))
                .andExpect(status().isForbidden());
        assertThat(nombre("SELECT count(*) FROM correction")).isZero();
    }
}

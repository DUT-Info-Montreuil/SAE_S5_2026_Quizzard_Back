package fr.iutmontreuil.quizzard.features.resultat.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ResultatRepository;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC18 de bout en bout sur PostgreSQL (sécurité fermée), avec le jeu de données de l'UC17 : contenu du fichier,
 * en-têtes HTTP, cas d'erreur, trace dans le journal et lecture cohérente pendant une correction.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/resultat/resultats-seance.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
@ExtendWith(OutputCaptureExtension.class)
class ExporterResultatsWebTest {

    private static final String FICHIER_NOTE = "\uFEFF" + """
            Rang;Nom;Prénom;Identifiant;Identité vérifiée;Pseudo;Q1 - Quel port pour HTTP ?;\
            Q2 - Reliez protocole et port;Q3 - Quel protocole sert à l'annuaire ?;Total
            1;Roux;Camille;croux;oui;Capybara;1000;800;0;1800
            1;Martin;Lou;lmartin;oui;Loutre;0;400;1400;1800
            3;;;;non;Renard;0;0;0;0
            """.replace("\n", "\r\n");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PlatformTransactionManager transactions;

    @MockitoSpyBean
    ResultatRepository resultats;

    @MockitoSpyBean
    JournalEvenements journal;

    private ResultActions exporter(Object idSession) throws Exception {
        return mvc.perform(get("/api/sessions/" + idSession + "/export.csv"));
    }

    private static String texte(ResultActions reponse) {
        return new String(reponse.andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private long nbTraces() {
        return jdbc.sql("SELECT count(*) FROM journal_evenement").query(Long.class).single();
    }

    @Test
    void une_seance_notee_s_exporte_avec_les_identites_meme_si_le_cours_est_archive() throws Exception {
        ResultActions reponse = exporter(5000)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-store"))
                // Une réponse libre reste à examiner : fichier provisoire.
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"resultats-quiz-reseaux-2026-10-06-provisoire.csv\""));

        assertThat(texte(reponse)).isEqualTo(FICHIER_NOTE);
    }

    @Test
    void une_seance_non_notee_s_exporte_sans_aucune_identite() throws Exception {
        ResultActions reponse = exporter(5001)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"resultats-quiz-d-echauffement-2026-10-08.csv\""));

        assertThat(texte(reponse)).isEqualTo("\uFEFFRang;Pseudo;Q1 - Prêt ?;Total\r\n1;Hibou;500;500\r\n");
    }

    @Test
    void une_seance_sans_participant_donne_l_en_tete_seul() throws Exception {
        jdbc.sql("DELETE FROM participant WHERE id_session = 5001").update();

        assertThat(texte(exporter(5001).andExpect(status().isOk())))
                .isEqualTo("\uFEFFRang;Pseudo;Q1 - Prêt ?;Total\r\n");
    }

    @Test
    void l_export_est_journalise_sans_donnee_personnelle(CapturedOutput logs) throws Exception {
        exporter(5000).andExpect(status().isOk());

        assertThat(jdbc.sql("SELECT type_action, acteur, cible, details FROM journal_evenement").query().listOfRows())
                .singleElement().satisfies(trace -> {
                    assertThat(trace).containsEntry("type_action", "resultats_exportes")
                            .containsEntry("acteur", "enseignant.test").containsEntry("cible", "5000");
                    assertThat(trace.get("details").toString()).contains("\"estNote\":true", "\"nbQuestions\":3",
                            "\"nbParticipants\":3", "\"nbReponsesAExaminer\":1");
                });
        assertThat(logs.getOut()).contains("resultats_exportes")
                .doesNotContain("Capybara", "Loutre", "Renard", "Martin", "croux", "resultats-quiz");
    }

    @Test
    void l_export_ne_modifie_aucun_score() throws Exception {
        exporter(5000).andExpect(status().isOk());

        assertThat(jdbc.sql("SELECT sum(score_total) FROM participant WHERE id_session = 5000")
                .query(Long.class).single()).isEqualTo(3600L);
    }

    @Test
    void une_seance_inconnue_d_un_autre_ou_non_terminee_est_refusee_en_json_sans_trace() throws Exception {
        exporter(9999)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andExpect(jsonPath("$.code").value("SEANCE_INTROUVABLE"))
                .andExpect(jsonPath("$.error").value("Cette séance n'existe pas ou a été supprimée."));
        exporter(5003)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Action non autorisée."));
        exporter(5002)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEANCE_NON_TERMINEE"))
                .andExpect(jsonPath("$.error").value("Cette séance n'est pas encore terminée."));
        exporter("abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La requête est mal formée."));
        assertThat(nbTraces()).isZero();
    }

    @Test
    void une_erreur_reste_en_json_meme_si_le_client_demande_du_csv() throws Exception {
        mvc.perform(get("/api/sessions/9999/export.csv").header(HttpHeaders.ACCEPT, "text/csv"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEANCE_INTROUVABLE"));
    }

    @Test
    void sans_connexion_ou_sans_le_role_enseignant_l_export_est_refuse() throws Exception {
        mvc.perform(get("/api/sessions/5000/export.csv").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sessions/5000/export.csv").with(user("admin").roles("ADMINISTRATEUR")))
                .andExpect(status().isForbidden());
        assertThat(nbTraces()).isZero();
    }

    @Test
    void si_le_journal_est_en_panne_aucun_fichier_n_est_envoye() throws Exception {
        doThrow(new DataAccessResourceFailureException("panne simulée")).when(journal)
                .actionSensible(anyString(), any());

        ResultActions reponse = exporter(5000)
                .andExpect(status().isInternalServerError())
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andExpect(jsonPath("$.code").value("ERREUR_SERVEUR"));
        assertThat(texte(reponse)).doesNotContain("Capybara", "Roux");
    }

    @Test
    void une_correction_enregistree_pendant_l_export_ne_melange_pas_deux_etats() throws Exception {
        // Entre la lecture des participants (totaux) et celle des réponses (points), une autre transaction valide la
        // réponse à examiner de Capybara : 700 points de plus.
        doAnswer(appel -> {
            TransactionTemplate autre = new TransactionTemplate(transactions);
            autre.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            autre.executeWithoutResult(_ -> {
                jdbc.sql("UPDATE reponse SET points_finaux = 700, statut_correction = 'VALIDEE' WHERE id_reponse = 5002")
                        .update();
                jdbc.sql("UPDATE participant SET score_total = 2500 WHERE id_participant = 5000").update();
            });
            return appel.callRealMethod();
        }).doCallRealMethod().when(resultats).listerReponses(anyLong());

        assertThat(texte(exporter(5000).andExpect(status().isOk()))).isEqualTo(FICHIER_NOTE);
        // L'export suivant voit la correction, et n'est plus provisoire.
        ResultActions suivant = exporter(5000).andExpect(header().string("Content-Disposition",
                "attachment; filename=\"resultats-quiz-reseaux-2026-10-06.csv\""));
        assertThat(texte(suivant)).contains("1;Roux;Camille;croux;oui;Capybara;1000;800;700;2500\r\n");
    }
}

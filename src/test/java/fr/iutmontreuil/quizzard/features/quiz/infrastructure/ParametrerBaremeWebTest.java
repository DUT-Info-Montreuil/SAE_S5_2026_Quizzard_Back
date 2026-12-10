package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
 * UC13 de bout en bout sur PostgreSQL (sécurité fermée) : {@code PUT /api/questions/{idQuestion}/bareme}. La
 * connexion (UC1) n'existe pas encore : l'enseignant connecté est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/questions-a-parametrer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class ParametrerBaremeWebTest {

    private static final String BAREME_VALIDE =
            "{\"pointsMax\": 1500, \"decroissanceTemps\": true, \"pointsPartiels\": true, \"dureeSec\": 30}";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions parametrer(long idQuestion, String corps) throws Exception {
        return mvc.perform(put("/api/questions/" + idQuestion + "/bareme").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    /** Colonnes du barème en base : {@code pointsMax|decroissance|partiels|dureeSec}. */
    private String baremeEnBase(long idQuestion) {
        return jdbc.sql("""
                        SELECT points_max || '|' || decroissance_temps || '|' || points_partiels || '|'
                               || coalesce(duree_sec::text, 'null')
                          FROM question WHERE id_question = :id
                        """).param("id", idQuestion).query(String.class).single();
    }

    @Test
    void le_bareme_est_enregistre_et_renvoye_pour_l_apercu() throws Exception {
        parametrer(3000, BAREME_VALIDE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuestion").value(3000))
                .andExpect(jsonPath("$.pointsMax").value(1500))
                .andExpect(jsonPath("$.decroissanceTemps").value(true))
                .andExpect(jsonPath("$.pointsPartiels").value(true))
                .andExpect(jsonPath("$.dureeSec").value(30))
                .andExpect(jsonPath("$.dureeEffectiveSec").value(30))
                .andExpect(jsonPath("$.pointsMinimumJuste").value(750))
                .andExpect(jsonPath("$.modifiable").value(true));

        assertThat(baremeEnBase(3000)).isEqualTo("1500|true|true|30");
        assertThat(jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = 'bareme_parametre'")
                .query(Long.class).single()).isZero();
    }

    @Test
    void une_duree_vide_reprend_celle_du_quiz_et_sans_decroissance_le_minimum_vaut_le_maximum() throws Exception {
        parametrer(3001, "{\"pointsMax\": 800, \"decroissanceTemps\": false, \"pointsPartiels\": false, "
                + "\"dureeSec\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeSec").doesNotExist())
                .andExpect(jsonPath("$.dureeEffectiveSec").value(20))
                .andExpect(jsonPath("$.pointsMinimumJuste").value(800));

        assertThat(baremeEnBase(3001)).isEqualTo("800|false|false|null");
    }

    @Test
    void la_route_est_idempotente() throws Exception {
        parametrer(3000, BAREME_VALIDE).andExpect(status().isOk());
        parametrer(3000, BAREME_VALIDE).andExpect(status().isOk()).andExpect(jsonPath("$.pointsMax").value(1500));

        assertThat(baremeEnBase(3000)).isEqualTo("1500|true|true|30");
    }

    @Test
    void le_bareme_reste_modifiable_apres_une_seance_terminee_meme_question_verrouillee() throws Exception {
        parametrer(3004, "{\"pointsMax\": 0, \"decroissanceTemps\": false, \"pointsPartiels\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeEffectiveSec").value(25))
                .andExpect(jsonPath("$.pointsMinimumJuste").value(0));

        assertThat(baremeEnBase(3004)).isEqualTo("0|false|true|null");
    }

    @Test
    void une_question_inexistante_archivee_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idQuestion : new long[] {9999, 3005, 3006, 3007, 3008}) {
            parametrer(idQuestion, BAREME_VALIDE)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"))
                    .andExpect(jsonPath("$.error").value("Question introuvable : rechargez l'éditeur."));
        }
        assertThat(baremeEnBase(3007)).isEqualTo("1000|true|false|null");
    }

    @Test
    void un_quiz_en_seance_ou_dont_la_seance_est_preparee_refuse_le_parametrage() throws Exception {
        for (long idQuestion : new long[] {3002, 3003}) {
            parametrer(idQuestion, BAREME_VALIDE)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("QUIZ_EN_SEANCE"))
                    .andExpect(jsonPath("$.error")
                            .value("Ce quiz est en cours de séance : réessayez après sa clôture."));
            assertThat(baremeEnBase(idQuestion)).isEqualTo("1000|true|false|null");
        }
    }

    @Test
    void des_points_maximum_hors_bornes_sont_refuses_sur_le_champ_pointsMax() throws Exception {
        parametrer(3000, "{\"pointsMax\": 2001, \"decroissanceTemps\": true, \"pointsPartiels\": false}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BAREME_INVALIDE"))
                .andExpect(jsonPath("$.champs.pointsMax").value("Les points maximum vont de 0 à 2 000."));
        parametrer(3000, "{\"pointsMax\": -1, \"decroissanceTemps\": true, \"pointsPartiels\": false}")
                .andExpect(status().isUnprocessableContent());

        assertThat(baremeEnBase(3000)).isEqualTo("1000|true|false|null");
    }

    @Test
    void des_points_partiels_sur_une_reponse_libre_sont_refuses() throws Exception {
        parametrer(3001, "{\"pointsMax\": 1000, \"decroissanceTemps\": true, \"pointsPartiels\": true}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BAREME_INVALIDE"))
                .andExpect(jsonPath("$.champs.pointsPartiels")
                        .value("Pas de points partiels pour une réponse libre."));

        assertThat(baremeEnBase(3001)).isEqualTo("1000|true|false|40");
    }

    @Test
    void une_duree_hors_bornes_est_refusee_sur_le_champ_dureeSec() throws Exception {
        for (int duree : new int[] {9, 601}) {
            parametrer(3000, "{\"pointsMax\": 1000, \"decroissanceTemps\": true, \"pointsPartiels\": false, "
                    + "\"dureeSec\": " + duree + "}")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("DUREE_INVALIDE"))
                    .andExpect(jsonPath("$.champs.dureeSec").value("La durée va de 10 s à 10 min."));
        }
        assertThat(baremeEnBase(3000)).isEqualTo("1000|true|false|null");
    }

    @Test
    void un_champ_obligatoire_absent_est_refuse_avec_requete_invalide() throws Exception {
        parametrer(3000, "{\"pointsMax\": 1000, \"decroissanceTemps\": true}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                .andExpect(jsonPath("$.champs.pointsPartiels").exists());
    }

    @Test
    void une_valeur_qui_n_est_pas_un_entier_est_refusee() throws Exception {
        parametrer(3000, "{\"pointsMax\": \"beaucoup\", \"decroissanceTemps\": true, \"pointsPartiels\": false}")
                .andExpect(status().isBadRequest());
        assertThat(baremeEnBase(3000)).isEqualTo("1000|true|false|null");
    }

    @Test
    @WithMockUser(username = "inconnu", roles = "ENSEIGNANT")
    void un_utilisateur_qui_n_est_pas_un_enseignant_connu_est_refuse() throws Exception {
        parametrer(3000, BAREME_VALIDE).andExpect(status().isUnauthorized());
    }

    @Test
    void sans_connexion_la_route_repond_401() throws Exception {
        mvc.perform(put("/api/questions/3000/bareme").with(csrf()).with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON).content(BAREME_VALIDE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sans_jeton_csrf_la_route_est_refusee() throws Exception {
        mvc.perform(put("/api/questions/3000/bareme")
                        .contentType(MediaType.APPLICATION_JSON).content(BAREME_VALIDE))
                .andExpect(status().isForbidden());
        assertThat(baremeEnBase(3000)).isEqualTo("1000|true|false|null");
    }
}

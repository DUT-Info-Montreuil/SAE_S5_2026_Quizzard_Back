package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
 * UC5 de bout en bout sur PostgreSQL (sécurité fermée) : {@code GET} et {@code PUT /api/quiz/{idQuiz}/duree}. La
 * connexion (UC1) n'existe pas encore : l'enseignant connecté est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/quiz-a-minuter.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class DureeQuizWebTest {

    private static final String DUREE_VALIDE = "{\"dureeParDefautSec\": 30}";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions definir(long idQuiz, String corps) throws Exception {
        return mvc.perform(put("/api/quiz/" + idQuiz + "/duree").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private ResultActions lire(long idQuiz) throws Exception {
        return mvc.perform(get("/api/quiz/" + idQuiz + "/duree"));
    }

    private int dureeEnBase(long idQuiz) {
        return jdbc.sql("SELECT duree_par_defaut_sec FROM quiz WHERE id_quiz = :id")
                .param("id", idQuiz).query(Integer.class).single();
    }

    @Test
    void la_duree_est_enregistree_et_renvoyee_avec_la_duree_effective_des_questions() throws Exception {
        definir(5000, DUREE_VALIDE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuiz").value(5000))
                .andExpect(jsonPath("$.dureeParDefautSec").value(30))
                .andExpect(jsonPath("$.modifiable").value(true))
                .andExpect(jsonPath("$.questions", hasSize(2)))
                .andExpect(jsonPath("$.questions[0].idQuestion").value(5000))
                .andExpect(jsonPath("$.questions[0].dureeSec").doesNotExist())
                .andExpect(jsonPath("$.questions[0].dureeEffectiveSec").value(30))
                .andExpect(jsonPath("$.questions[1].idQuestion").value(5001))
                .andExpect(jsonPath("$.questions[1].dureeSec").value(45))
                .andExpect(jsonPath("$.questions[1].dureeEffectiveSec").value(45));

        assertThat(dureeEnBase(5000)).isEqualTo(30);
        // Pas une action sensible : rien dans journal_evenement.
        assertThat(jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = 'duree_quiz_definie'")
                .query(Long.class).single()).isZero();
        // La durée propre des questions ne change pas.
        assertThat(jdbc.sql("SELECT duree_sec FROM question WHERE id_question = 5001")
                .query(Integer.class).single()).isEqualTo(45);
    }

    @Test
    void la_route_est_idempotente_et_accepte_les_bornes() throws Exception {
        definir(5000, "{\"dureeParDefautSec\": 600}").andExpect(status().isOk());
        definir(5000, "{\"dureeParDefautSec\": 600}").andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeParDefautSec").value(600));
        definir(5000, "{\"dureeParDefautSec\": 10}").andExpect(status().isOk());

        assertThat(dureeEnBase(5000)).isEqualTo(10);
    }

    @Test
    void la_lecture_renvoie_la_duree_enregistree() throws Exception {
        lire(5000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeParDefautSec").value(20))
                .andExpect(jsonPath("$.questions", hasSize(2)))
                .andExpect(jsonPath("$.questions[0].dureeEffectiveSec").value(20))
                .andExpect(jsonPath("$.modifiable").value(true));
    }

    @Test
    void un_quiz_en_seance_ou_dont_la_seance_est_preparee_se_lit_mais_refuse_une_nouvelle_duree() throws Exception {
        for (long idQuiz : new long[] {5001, 5002}) {
            lire(idQuiz)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.modifiable").value(false));
            definir(idQuiz, DUREE_VALIDE)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("QUIZ_EN_SEANCE"))
                    .andExpect(jsonPath("$.error")
                            .value("Ce quiz est en cours de séance : réessayez après sa clôture."));
            assertThat(dureeEnBase(idQuiz)).isEqualTo(20);
        }
    }

    @Test
    void apres_une_seance_terminee_la_duree_change_sans_toucher_la_copie_figee() throws Exception {
        definir(5003, "{\"dureeParDefautSec\": 90}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].dureeEffectiveSec").value(90));

        assertThat(dureeEnBase(5003)).isEqualTo(90);
        assertThat(jdbc.sql("SELECT duree_sec FROM seance_question WHERE id_session = 5002 AND id_question = 5005")
                .query(Integer.class).single()).isEqualTo(25);
    }

    @Test
    void un_quiz_inexistant_archive_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idQuiz : new long[] {9999, 5004, 5005, 5006}) {
            definir(idQuiz, DUREE_VALIDE)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUIZ_INTROUVABLE"))
                    .andExpect(jsonPath("$.error").value("Quiz introuvable : rechargez l'éditeur."));
            lire(idQuiz)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUIZ_INTROUVABLE"));
        }
        assertThat(dureeEnBase(5006)).isEqualTo(20);
    }

    @Test
    void une_duree_hors_bornes_est_refusee_sur_le_champ_dureeParDefautSec() throws Exception {
        for (int duree : new int[] {9, 601, 0, -1}) {
            definir(5000, "{\"dureeParDefautSec\": " + duree + "}")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("DUREE_INVALIDE"))
                    .andExpect(jsonPath("$.champs.dureeParDefautSec").value("La durée va de 10 s à 10 min."));
        }
        assertThat(dureeEnBase(5000)).isEqualTo(20);
    }

    @Test
    void une_duree_absente_est_refusee_avec_requete_invalide() throws Exception {
        for (String corps : new String[] {"{}", "{\"dureeParDefautSec\": null}"}) {
            definir(5000, corps)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                    .andExpect(jsonPath("$.champs.dureeParDefautSec").exists());
        }
        assertThat(dureeEnBase(5000)).isEqualTo(20);
    }

    @Test
    void une_valeur_qui_n_est_pas_un_entier_est_refusee() throws Exception {
        definir(5000, "{\"dureeParDefautSec\": \"longtemps\"}").andExpect(status().isBadRequest());
        assertThat(dureeEnBase(5000)).isEqualTo(20);
    }

    @Test
    @WithMockUser(username = "inconnu", roles = "ENSEIGNANT")
    void un_utilisateur_qui_n_est_pas_un_enseignant_connu_est_refuse() throws Exception {
        definir(5000, DUREE_VALIDE).andExpect(status().isUnauthorized());
        lire(5000).andExpect(status().isUnauthorized());
    }

    @Test
    void sans_connexion_la_route_repond_401() throws Exception {
        mvc.perform(put("/api/quiz/5000/duree").with(csrf()).with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON).content(DUREE_VALIDE))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/quiz/5000/duree").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    void sans_jeton_csrf_la_route_est_refusee() throws Exception {
        mvc.perform(put("/api/quiz/5000/duree")
                        .contentType(MediaType.APPLICATION_JSON).content(DUREE_VALIDE))
                .andExpect(status().isForbidden());
        assertThat(dureeEnBase(5000)).isEqualTo(20);
    }
}

package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * Lecture du barème (UC13) de bout en bout sur PostgreSQL : {@code GET /api/questions/{idQuestion}/bareme}, qui
 * remplit le formulaire de E3 avant « Enregistrer ». Même jeu de test que le paramétrage.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/questions-a-parametrer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class LireBaremeWebTest {

    @Autowired
    MockMvc mvc;

    private ResultActions lire(long idQuestion) throws Exception {
        return mvc.perform(get("/api/questions/" + idQuestion + "/bareme"));
    }

    @Test
    void le_bareme_enregistre_est_renvoye_avec_l_apercu() throws Exception {
        lire(3001)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuestion").value(3001))
                .andExpect(jsonPath("$.pointsMax").value(1000))
                .andExpect(jsonPath("$.decroissanceTemps").value(true))
                .andExpect(jsonPath("$.pointsPartiels").value(false))
                .andExpect(jsonPath("$.dureeSec").value(40))
                .andExpect(jsonPath("$.dureeEffectiveSec").value(40))
                .andExpect(jsonPath("$.pointsMinimumJuste").value(500))
                .andExpect(jsonPath("$.modifiable").value(true));
    }

    @Test
    void sans_duree_propre_la_duree_effective_est_celle_du_quiz() throws Exception {
        lire(3004)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeSec").doesNotExist())
                .andExpect(jsonPath("$.dureeEffectiveSec").value(25))
                .andExpect(jsonPath("$.modifiable").value(true));
    }

    @Test
    void un_quiz_en_seance_ou_dont_la_seance_est_preparee_se_lit_mais_n_est_pas_modifiable() throws Exception {
        for (long idQuestion : new long[] {3002, 3003}) {
            lire(idQuestion)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.modifiable").value(false));
        }
    }

    @Test
    void une_question_inexistante_archivee_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idQuestion : new long[] {9999, 3005, 3006, 3007, 3008}) {
            lire(idQuestion)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"));
        }
    }

    @Test
    @WithMockUser(username = "inconnu", roles = "ENSEIGNANT")
    void un_utilisateur_qui_n_est_pas_un_enseignant_connu_est_refuse() throws Exception {
        lire(3000).andExpect(status().isUnauthorized());
    }

    @Test
    void sans_connexion_la_route_repond_401() throws Exception {
        mvc.perform(get("/api/questions/3000/bareme").with(anonymous())).andExpect(status().isUnauthorized());
    }
}

package fr.iutmontreuil.quizzard.features.classement.infrastructure;

import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * Classement projeté (E6) de bout en bout sur PostgreSQL. L'enseignant connecté est simulé par
 * {@code @WithMockUser}, son nom étant son identifiant LDAP.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/classement/seances-a-classer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class ClassementSeanceWebTest {

    @Autowired
    MockMvc mvc;

    @Test
    void le_classement_est_celui_de_la_derniere_question_close_sans_la_question_ouverte() throws Exception {
        mvc.perform(get("/api/sessions/5000/classement"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.titre").value("Quiz réseaux"))
                .andExpect(jsonPath("$.position").value(2))
                .andExpect(jsonPath("$.cumule").value(false))
                .andExpect(jsonPath("$.nombreParticipants").value(3))
                .andExpect(jsonPath("$.lignes.length()").value(3))
                .andExpect(jsonPath("$.lignes[0].rang").value(1))
                .andExpect(jsonPath("$.lignes[0].pseudonyme").value("Bob"))
                .andExpect(jsonPath("$.lignes[0].scoreTotal").value(1300))
                .andExpect(jsonPath("$.lignes[0].evolution").value(1))
                .andExpect(jsonPath("$.lignes[1].pseudonyme").value("Alice"))
                .andExpect(jsonPath("$.lignes[1].evolution").value(-1))
                .andExpect(jsonPath("$.lignes[2].pseudonyme").value("Chloé"))
                .andExpect(jsonPath("$.lignes[2].scoreTotal").value(900))
                .andExpect(jsonPath("$.lignes[2].evolution").value(0));
    }

    @Test
    void aucune_identite_ne_sort_dans_le_classement() throws Exception {
        mvc.perform(get("/api/sessions/5000/classement"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(Matchers.containsString("Martin"))))
                .andExpect(content().string(not(Matchers.containsString("alice.l"))))
                .andExpect(jsonPath("$.lignes[0].idParticipant").doesNotExist());
    }

    @Test
    void avant_la_premiere_cloture_la_liste_est_vide_sans_erreur() throws Exception {
        mvc.perform(get("/api/sessions/5001/classement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(0))
                .andExpect(jsonPath("$.nombreParticipants").value(1))
                .andExpect(jsonPath("$.lignes.length()").value(0));
    }

    @Test
    void la_seance_d_un_autre_enseignant_est_refusee() throws Exception {
        mvc.perform(get("/api/sessions/5002/classement"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Action non autorisée."));
    }

    @Test
    void une_seance_inconnue_repond_404() throws Exception {
        mvc.perform(get("/api/sessions/9999/classement"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEANCE_INTROUVABLE"));
    }

    @Test
    void sans_connexion_la_route_repond_401() throws Exception {
        mvc.perform(get("/api/sessions/5000/classement").with(anonymous()))
                .andExpect(status().isUnauthorized());
    }
}

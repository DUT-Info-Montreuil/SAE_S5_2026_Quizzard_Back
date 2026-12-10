package fr.iutmontreuil.quizzard.features.cours.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.hamcrest.Matchers;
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
 * UC11 « Intégrer le classement au cours » de bout en bout sur PostgreSQL (sécurité fermée). L'enseignant connecté
 * est simulé par {@code @WithMockUser}, son nom étant son identifiant LDAP.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql({"/cours/cours-a-modifier.sql", "/cours/classements.sql"})
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class InsererPageClassementWebTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions inserer(long idCours, long idVersion, String corps) throws Exception {
        return mvc.perform(post("/api/cours/" + idCours + "/versions/" + idVersion + "/pages").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private long nombreDePages() {
        return jdbc.sql("SELECT count(*) FROM page_inseree").query(Long.class).single();
    }

    @Test
    void la_page_de_classement_est_inseree_avec_son_repere_et_la_liste_a_jour() throws Exception {
        inserer(2000, 2001, "{\"numeroPage\": 6, \"ordre\": 0, \"idClassement\": 2000,"
                + " \"repereTexte\": \"  fin   de la page 6 \"}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", Matchers.matchesPattern("/api/cours/2000/pages/\\d+")))
                .andExpect(jsonPath("$.idPage").isNumber())
                .andExpect(jsonPath("$.idClassement").value(2000))
                .andExpect(jsonPath("$.nomClassement").value("Classement du semestre"))
                .andExpect(jsonPath("$.numeroPage").value(6))
                .andExpect(jsonPath("$.ordre").value(0))
                .andExpect(jsonPath("$.pages.length()").value(2))
                .andExpect(jsonPath("$.pages[0].type").value("QUIZ"))
                .andExpect(jsonPath("$.pages[0].idClassement").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.pages[0].nomClassement").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.pages[1].type").value("CLASSEMENT"))
                .andExpect(jsonPath("$.pages[1].idQuestion").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.pages[1].idQuiz").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.pages[1].idClassement").value(2000))
                .andExpect(jsonPath("$.pages[1].nomClassement").value("Classement du semestre"));

        assertThat(jdbc.sql("""
                        SELECT repere_texte || '|' || valide || '|' || coalesce(id_question::text, 'null')
                          FROM page_inseree WHERE id_classement = 2000
                        """).query(String.class).single())
                .isEqualTo("fin de la page 6|true|null");
        assertThat(jdbc.sql("SELECT date_modification > '2026-01-01' FROM cours WHERE id_cours = 2000")
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void le_meme_classement_peut_etre_insere_a_plusieurs_endroits_et_decale_les_pages_suivantes() throws Exception {
        inserer(2000, 2001, "{\"numeroPage\": 2, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isCreated());
        inserer(2000, 2001, "{\"numeroPage\": 2, \"ordre\": 2, \"idClassement\": 2000}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pages[*].type").value(Matchers.contains("CLASSEMENT", "QUIZ", "CLASSEMENT")));

        List<String> pages = jdbc.sql("""
                        SELECT coalesce(id_question::text, 'C') || '@' || numero_page || ',' || ordre
                          FROM page_inseree WHERE id_version = 2001 ORDER BY numero_page, ordre
                        """).query(String.class).list();
        assertThat(pages).containsExactly("C@2,0", "2000@2,1", "C@2,2");
    }

    @Test
    void la_lecture_et_le_deplacement_des_pages_portent_le_classement() throws Exception {
        inserer(2000, 2001, "{\"numeroPage\": 6, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isCreated());
        long idPage = jdbc.sql("SELECT id_page FROM page_inseree WHERE id_classement = 2000").query(Long.class)
                .single();

        mvc.perform(get("/api/cours/2000/versions/2001/pages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].idClassement").value(2000))
                .andExpect(jsonPath("$[1].nomClassement").value("Classement du semestre"))
                .andExpect(jsonPath("$[0].idClassement").value(Matchers.nullValue()));

        mvc.perform(patch("/api/pages/" + idPage).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"numeroPage\": 1, \"ordre\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("CLASSEMENT"))
                .andExpect(jsonPath("$[0].numeroPage").value(1))
                .andExpect(jsonPath("$[0].idClassement").value(2000))
                .andExpect(jsonPath("$[0].nomClassement").value("Classement du semestre"));
    }

    @Test
    void un_classement_d_un_autre_enseignant_repond_comme_un_classement_inexistant() throws Exception {
        inserer(2000, 2001, "{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2001}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSEMENT_INTROUVABLE"))
                .andExpect(jsonPath("$.error").value("Classement introuvable."));
        inserer(2000, 2001, "{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 9999}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSEMENT_INTROUVABLE"));
        assertThat(nombreDePages()).isEqualTo(1);
    }

    @Test
    void un_cours_d_un_autre_enseignant_repond_comme_un_cours_inexistant() throws Exception {
        inserer(2002, 2003, "{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURS_INTROUVABLE"));
    }

    @Test
    void un_cours_archive_ou_une_version_perimee_refuse_l_insertion() throws Exception {
        inserer(2001, 2002, "{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURS_ARCHIVE"));
        inserer(2000, 2000, "{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_PERIMEE"));
        assertThat(nombreDePages()).isEqualTo(1);
    }

    @Test
    void un_emplacement_hors_du_cours_est_refuse_et_rien_n_est_cree() throws Exception {
        inserer(2000, 2001, "{\"numeroPage\": 13, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EMPLACEMENT_INVALIDE"));
        inserer(2000, 2001, "{\"numeroPage\": 2, \"ordre\": 2, \"idClassement\": 2000}")
                .andExpect(status().isUnprocessableContent());
        assertThat(nombreDePages()).isEqualTo(1);
    }

    @Test
    void un_corps_incomplet_ou_negatif_est_refuse_avec_requete_invalide() throws Exception {
        inserer(2000, 2001, "{\"numeroPage\": 1, \"ordre\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                .andExpect(jsonPath("$.error").value("Certaines valeurs sont invalides."))
                .andExpect(jsonPath("$.champs.idClassement").exists());
        inserer(2000, 2001, "{\"numeroPage\": -1, \"ordre\": 0, \"idClassement\": 2000}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.champs.numeroPage").exists());
        inserer(2000, 2001, "{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2000, \"repereTexte\": \""
                + "a".repeat(301) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.champs.repereTexte").exists());
        assertThat(nombreDePages()).isEqualTo(1);
    }

    @Test
    void sans_connexion_la_route_repond_401() throws Exception {
        mvc.perform(post("/api/cours/2000/versions/2001/pages").with(csrf()).with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2000}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void connecte_sans_jeton_csrf_la_route_repond_403() throws Exception {
        mvc.perform(post("/api/cours/2000/versions/2001/pages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroPage\": 1, \"ordre\": 0, \"idClassement\": 2000}"))
                .andExpect(status().isForbidden());
    }
}

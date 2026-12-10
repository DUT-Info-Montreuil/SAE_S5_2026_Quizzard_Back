package fr.iutmontreuil.quizzard.features.classement.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
 * UC10 « Créer un classement et le relier à des quiz » de bout en bout sur PostgreSQL (sécurité fermée). L'enseignant
 * connecté est simulé par {@code @WithMockUser}, son nom étant son identifiant LDAP.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/classement/classements-a-gerer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class ClassementWebTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions creer(String corps) throws Exception {
        return mvc.perform(post("/api/classements").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private ResultActions modifier(long idClassement, String corps) throws Exception {
        return mvc.perform(put("/api/classements/" + idClassement).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    /** Le journal n'est pas vidé par le jeu de test (aucune clé étrangère) : on compte l'écart. */
    private long suppressionsJournalisees() {
        return jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = 'classement_supprime'")
                .query(Long.class).single();
    }

    private List<Long> quizRelies(long idClassement) {
        return jdbc.sql("SELECT id_quiz FROM classement_quiz WHERE id_classement = :id ORDER BY id_quiz")
                .param("id", idClassement).query(Long.class).list();
    }

    // ---- Lister ----

    @Test
    void mes_classements_donnent_nom_nombre_de_quiz_et_de_cours_tries_par_nom() throws Exception {
        mvc.perform(get("/api/classements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nom").value("Révisions"))
                .andExpect(jsonPath("$[0].nombreQuiz").value(1))
                .andExpect(jsonPath("$[0].nombreCours").value(1))
                .andExpect(jsonPath("$[1].idClassement").value(6000))
                .andExpect(jsonPath("$[1].nom").value("Semestre 5"))
                .andExpect(jsonPath("$[1].nombreQuiz").value(2))
                .andExpect(jsonPath("$[1].nombreCours").value(2));
    }

    @Test
    void les_quiz_a_cocher_sont_ceux_de_l_enseignant_groupes_par_cours() throws Exception {
        mvc.perform(get("/api/classements/quiz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].titre").value("Programmation avancée"))
                .andExpect(jsonPath("$[0].quiz.length()").value(2))
                .andExpect(jsonPath("$[0].quiz[0].idQuiz").value(6000))
                .andExpect(jsonPath("$[0].quiz[0].nombreParticipants").value(2))
                .andExpect(jsonPath("$[0].quiz[1].idQuiz").value(6001))
                .andExpect(jsonPath("$[0].quiz[1].nombreParticipants").value(0))
                .andExpect(jsonPath("$[1].titre").value("Structures de données"))
                .andExpect(jsonPath("$[1].quiz[0].nombreParticipants").value(2))
                .andExpect(content().string(not(containsString("Quiz de l'autre"))));
    }

    // ---- Consulter ----

    @Test
    void le_classement_cumule_additionne_les_seances_closes_des_quiz_relies() throws Exception {
        mvc.perform(get("/api/classements/6000"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.nom").value("Semestre 5"))
                .andExpect(jsonPath("$.cumule").value(true))
                .andExpect(jsonPath("$.nombreQuiz").value(2))
                .andExpect(jsonPath("$.nombreCours").value(2))
                .andExpect(jsonPath("$.nombreParticipants").value(4))
                .andExpect(jsonPath("$.quiz[0].idQuiz").value(6000))
                .andExpect(jsonPath("$.quiz[0].titreCours").value("Programmation avancée"))
                .andExpect(jsonPath("$.quiz[0].nombreSeances").value(2))
                .andExpect(jsonPath("$.quiz[1].idQuiz").value(6002))
                .andExpect(jsonPath("$.quiz[1].nombreSeances").value(1))
                .andExpect(jsonPath("$.lignes.length()").value(4))
                .andExpect(jsonPath("$.lignes[0].rang").value(1))
                .andExpect(jsonPath("$.lignes[0].pseudonyme").value("Lili"))
                .andExpect(jsonPath("$.lignes[0].scoreTotal").value(1500))
                .andExpect(jsonPath("$.lignes[0].nombreSeances").value(2))
                .andExpect(jsonPath("$.lignes[1].pseudonyme").value("Chloé"))
                .andExpect(jsonPath("$.lignes[2].pseudonyme").value("Bob"))
                .andExpect(jsonPath("$.lignes[3].pseudonyme").value("David"))
                .andExpect(jsonPath("$.lignes[3].scoreTotal").value(700));
    }

    @Test
    void aucune_identite_ni_seance_en_cours_ne_sort_dans_le_classement() throws Exception {
        mvc.perform(get("/api/classements/6000"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("alice.l"))))
                .andExpect(content().string(not(containsString("Martin"))))
                .andExpect(content().string(not(containsString("Zoé"))));
    }

    @Test
    void le_classement_d_un_autre_enseignant_repond_comme_s_il_n_existait_pas() throws Exception {
        mvc.perform(get("/api/classements/6002"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSEMENT_INTROUVABLE"));
        mvc.perform(get("/api/classements/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSEMENT_INTROUVABLE"));
    }

    // ---- Créer ----

    @Test
    void creer_un_classement_l_enregistre_avec_ses_quiz_et_renvoie_son_detail() throws Exception {
        creer("{\"nom\": \"  Partiel  \", \"idQuiz\": [6002, 6000, 6002]}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", Matchers.matchesPattern("/api/classements/\\d+")))
                .andExpect(jsonPath("$.idClassement").isNumber())
                .andExpect(jsonPath("$.nom").value("Partiel"))
                .andExpect(jsonPath("$.cumule").value(true))
                .andExpect(jsonPath("$.lignes[0].pseudonyme").value("Lili"));

        Long id = jdbc.sql("SELECT id_classement FROM classement WHERE nom = 'Partiel' AND id_enseignant = 6000")
                .query(Long.class).single();
        assertThat(quizRelies(id)).containsExactly(6000L, 6002L);
    }

    @Test
    void un_classement_d_un_seul_quiz_est_simple() throws Exception {
        creer("{\"nom\": \"Relier\", \"idQuiz\": [6002]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cumule").value(false))
                .andExpect(jsonPath("$.nombreParticipants").value(2));
    }

    @Test
    void un_nom_deja_utilise_est_refuse_en_409() throws Exception {
        creer("{\"nom\": \"semestre 5\", \"idQuiz\": [6001]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOM_CLASSEMENT_DEJA_UTILISE"));
    }

    @Test
    void le_nom_d_un_classement_d_un_autre_enseignant_reste_libre() throws Exception {
        creer("{\"nom\": \"Classement de l'autre\", \"idQuiz\": [6001]}").andExpect(status().isCreated());
    }

    @Test
    void un_nom_vide_ou_absent_est_refuse_en_422() throws Exception {
        creer("{\"nom\": \"   \", \"idQuiz\": [6001]}")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("NOM_CLASSEMENT_INVALIDE"))
                .andExpect(jsonPath("$.champs.nom").exists());
        creer("{\"idQuiz\": [6001]}")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("NOM_CLASSEMENT_INVALIDE"));
    }

    @Test
    void un_classement_sans_quiz_est_refuse_en_422() throws Exception {
        creer("{\"nom\": \"Vide\", \"idQuiz\": []}")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("CLASSEMENT_SANS_QUIZ"))
                .andExpect(jsonPath("$.champs.idQuiz").exists());
        creer("{\"nom\": \"Vide\"}")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("CLASSEMENT_SANS_QUIZ"));
    }

    @Test
    void un_identifiant_de_quiz_nul_est_une_requete_invalide() throws Exception {
        creer("{\"nom\": \"Nul\", \"idQuiz\": [6000, null]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));
    }

    @Test
    void relier_le_quiz_d_un_autre_enseignant_est_refuse_sans_rien_creer() throws Exception {
        creer("{\"nom\": \"Pirate\", \"idQuiz\": [6000, 6003]}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QUIZ_INTROUVABLE"));

        assertThat(jdbc.sql("SELECT count(*) FROM classement WHERE nom = 'Pirate'").query(Long.class).single())
                .isZero();
    }

    // ---- Modifier ----

    @Test
    void delier_un_quiz_recalcule_le_classement() throws Exception {
        modifier(6000, "{\"nom\": \"Semestre 5 (S1)\", \"idQuiz\": [6000]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Semestre 5 (S1)"))
                .andExpect(jsonPath("$.cumule").value(false))
                .andExpect(jsonPath("$.nombreParticipants").value(2))
                .andExpect(jsonPath("$.lignes[0].pseudonyme").value("Lili"))
                .andExpect(jsonPath("$.lignes[1].pseudonyme").value("Bob"));

        assertThat(quizRelies(6000)).containsExactly(6000L);
    }

    @Test
    void relier_un_quiz_supplementaire_l_ajoute_au_cumul() throws Exception {
        modifier(6000, "{\"nom\": \"Semestre 5\", \"idQuiz\": [6000, 6001, 6002]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreQuiz").value(3));

        assertThat(quizRelies(6000)).containsExactly(6000L, 6001L, 6002L);
    }

    @Test
    void renommer_avec_le_nom_d_un_autre_de_ses_classements_est_refuse() throws Exception {
        modifier(6000, "{\"nom\": \"Révisions\", \"idQuiz\": [6000]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOM_CLASSEMENT_DEJA_UTILISE"));

        assertThat(quizRelies(6000)).containsExactly(6000L, 6002L);
    }

    @Test
    void modifier_le_classement_d_un_autre_enseignant_repond_404() throws Exception {
        modifier(6002, "{\"nom\": \"Volé\", \"idQuiz\": [6000]}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSEMENT_INTROUVABLE"));
    }

    // ---- Supprimer ----

    @Test
    void supprimer_retire_le_classement_ses_liaisons_et_ses_pages_et_resserre_les_rangs() throws Exception {
        long journalAvant = suppressionsJournalisees();

        mvc.perform(delete("/api/classements/6000").with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(jdbc.sql("SELECT count(*) FROM classement WHERE id_classement = 6000").query(Long.class).single())
                .isZero();
        assertThat(quizRelies(6000)).isEmpty();
        assertThat(jdbc.sql("SELECT id_page || ':' || ordre FROM page_inseree WHERE id_version = 6000")
                .query(String.class).list()).containsExactly("6001:0");
        assertThat(jdbc.sql("SELECT date_modification > TIMESTAMP '2026-06-01' FROM cours WHERE id_cours = 6000")
                .query(Boolean.class).single()).isTrue();
        assertThat(suppressionsJournalisees()).isEqualTo(journalAvant + 1);
        assertThat(jdbc.sql("SELECT count(*) FROM participant").query(Long.class).single())
                .as("l'historique des séances reste intact").isEqualTo(6L);
    }

    @Test
    void supprimer_le_classement_d_un_autre_enseignant_repond_404_et_ne_retire_rien() throws Exception {
        mvc.perform(delete("/api/classements/6002").with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSEMENT_INTROUVABLE"));

        assertThat(quizRelies(6002)).containsExactly(6003L);
    }

    // ---- Sécurité ----

    @Test
    void sans_connexion_les_routes_repondent_401() throws Exception {
        mvc.perform(get("/api/classements").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/classements/6000").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    void une_ecriture_sans_jeton_csrf_est_refusee() throws Exception {
        mvc.perform(post("/api/classements").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\": \"Sans CSRF\", \"idQuiz\": [6000]}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/classements/6000")).andExpect(status().isForbidden());
    }
}

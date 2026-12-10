package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * {@code DELETE /api/questions/{idQuestion}} de bout en bout sur PostgreSQL (sécurité fermée). L'enseignant connecté
 * est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/questions-a-archiver.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class ArchiverQuestionWebTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions archiver(long idQuestion) throws Exception {
        return mvc.perform(delete("/api/questions/" + idQuestion).with(csrf()));
    }

    private boolean archivee(long idQuestion) {
        return jdbc.sql("SELECT archivee FROM question WHERE id_question = :id").param("id", idQuestion)
                .query(Boolean.class).single();
    }

    /** Pages d'une version, sous la forme « idPage@numeroPage,ordre », dans l'ordre d'affichage. */
    private List<String> pages(long idVersion) {
        return jdbc.sql("""
                        SELECT id_page || '@' || numero_page || ',' || ordre FROM page_inseree
                         WHERE id_version = :id ORDER BY numero_page, ordre
                        """)
                .param("id", idVersion).query(String.class).list();
    }

    /** Le journal n'est pas vidé entre les tests : on compte ce que l'archivage ajoute. */
    private long archivagesJournalises() {
        return jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = 'question_archivee'")
                .query(Long.class).single();
    }

    @Test
    void une_question_jouee_est_archivee_et_sa_page_retiree_de_la_derniere_version_seulement() throws Exception {
        long journalAvant = archivagesJournalises();

        archiver(4100).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(archivee(4100)).isTrue();
        assertThat(pages(4101)).containsExactly("4102@2,0", "4103@3,0");
        assertThat(pages(4100)).containsExactly("4100@2,0");
        assertThat(archivagesJournalises()).isEqualTo(journalAvant + 1);
        assertThat(jdbc.sql("SELECT date_modification FROM cours WHERE id_cours = 4100")
                .query(LocalDateTime.class).single()).isAfter(LocalDateTime.of(2026, 1, 1, 8, 0));
    }

    @Test
    void rien_n_est_efface_le_contenu_et_l_image_restent_avec_la_question_archivee() throws Exception {
        archiver(4100).andExpect(status().isNoContent());

        assertThat(jdbc.sql("SELECT count(*) FROM proposition WHERE id_question = 4100").query(Long.class).single())
                .isEqualTo(2);
        assertThat(jdbc.sql("SELECT id_question FROM image WHERE id_image = 4100").query(Long.class).single())
                .isEqualTo(4100);
    }

    @Test
    void une_question_deja_archivee_repond_404_au_second_appel() throws Exception {
        archiver(4101).andExpect(status().isNoContent());
        archiver(4101)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"));
    }

    @Test
    void une_question_inexistante_archivee_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idQuestion : new long[] {9999, 4104, 4103}) {
            archiver(idQuestion)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"));
        }
        assertThat(archivee(4103)).isFalse();
        assertThat(pages(4102)).containsExactly("4104@1,0");
    }

    @Test
    void un_quiz_en_seance_refuse_l_archivage() throws Exception {
        archiver(4102)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUIZ_EN_SEANCE"));

        assertThat(archivee(4102)).isFalse();
        assertThat(pages(4101)).contains("4103@3,0");
    }

    @Test
    void un_visiteur_est_refuse() throws Exception {
        mvc.perform(delete("/api/questions/4100").with(anonymous()).with(csrf()))
                .andExpect(status().isUnauthorized());
        assertThat(archivee(4100)).isFalse();
    }
}

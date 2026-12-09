package fr.iutmontreuil.quizzard.features.classement.infrastructure;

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

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/** « Mes classements » de bout en bout sur PostgreSQL ; l'enseignant connecté est simulé par {@code @WithMockUser}. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql({"/cours/cours-a-modifier.sql", "/cours/classements.sql", "/classement/classements-a-lister.sql"})
class ClassementWebTest {

    @Autowired
    MockMvc mvc;

    @Test
    @WithMockUser(username = "enseignant.test")
    void l_enseignant_voit_ses_classements_tries_par_nom_avec_quiz_et_cours() throws Exception {
        mvc.perform(get("/api/classements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].idClassement").value(2002))
                .andExpect(jsonPath("$[0].nom").value("Annuel"))
                .andExpect(jsonPath("$[0].nbQuiz").value(2))
                .andExpect(jsonPath("$[0].nbCours").value(1))
                .andExpect(jsonPath("$[1].idClassement").value(2000))
                .andExpect(jsonPath("$[1].nom").value("Classement du semestre"))
                .andExpect(jsonPath("$[1].nbQuiz").value(0))
                .andExpect(jsonPath("$[1].nbCours").value(0));
    }

    @Test
    @WithMockUser(username = "autre.enseignant")
    void les_classements_d_un_autre_enseignant_ne_sont_pas_listes() throws Exception {
        mvc.perform(get("/api/classements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idClassement").value(2001));
    }
}

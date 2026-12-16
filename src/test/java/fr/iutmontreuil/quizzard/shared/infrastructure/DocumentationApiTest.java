package fr.iutmontreuil.quizzard.shared.infrastructure;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/** Documentation Swagger/OpenAPI : générée depuis les contrôleurs, réservée aux comptes connectés. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DocumentationApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void le_schema_openapi_est_refuse_sans_connexion() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void le_schema_openapi_decrit_les_routes_de_l_api() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("API Quizzard"))
                .andExpect(jsonPath("$.paths['/api/public/sessions/{codeAcces}/classement/moi']").exists());
    }

    @Test
    @WithMockUser
    void swagger_ui_est_servie_par_l_application() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("swagger-ui")));
    }
}

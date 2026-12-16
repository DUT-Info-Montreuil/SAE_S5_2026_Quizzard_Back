package fr.iutmontreuil.quizzard.shared.infrastructure;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * Contrôle de rôle (QUIZZARD-152) : un administrateur qui appelle une route enseignant, ou un enseignant qui appelle
 * une route d'administration, reçoit 403 au format commun, et non 404.
 */
class ControleRolesWebTest {

    static final String ADMINISTRATEUR = "admin.roles";
    static final String ENSEIGNANT = "enseignant.roles";

    static void creerComptes(JdbcClient jdbc) {
        creerCompte(jdbc, ADMINISTRATEUR, "ADMINISTRATEUR");
        creerCompte(jdbc, ENSEIGNANT, "ENSEIGNANT");
    }

    private static void creerCompte(JdbcClient jdbc, String identifiant, String role) {
        jdbc.sql("""
                        INSERT INTO enseignant (identifiant_ldap, nom, prenom, origine_compte, role, date_creation)
                        VALUES (:identifiant, 'Nom', 'Prenom', 'LOCAL', :role, :maintenant)
                        ON CONFLICT (identifiant_ldap) DO NOTHING
                        """)
                .param("identifiant", identifiant)
                .param("role", role)
                .param("maintenant", LocalDateTime.now())
                .update();
    }

    @Nested
    @SpringBootTest
    @AutoConfigureMockMvc
    @Import(TestcontainersConfiguration.class)
    class SecuriteFermee {

        @Autowired
        MockMvc mvc;

        @Autowired
        JdbcClient jdbc;

        @BeforeEach
        void comptes() {
            creerComptes(jdbc);
        }

        @Test
        @WithMockUser(username = ADMINISTRATEUR, roles = "ADMINISTRATEUR")
        void un_administrateur_sur_une_route_enseignant_recoit_403() throws Exception {
            mvc.perform(get("/api/cours"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("Action non autorisée."))
                    .andExpect(jsonPath("$.request_id").isNotEmpty());
            mvc.perform(get("/api/cours/{idCours}", 999_999)).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = ENSEIGNANT, roles = "ENSEIGNANT")
        void un_enseignant_sur_une_route_d_administration_recoit_403() throws Exception {
            mvc.perform(get("/api/admin/fichiers/orphelins"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("Action non autorisée."));
        }

        @Test
        @WithMockUser(username = ENSEIGNANT, roles = "ENSEIGNANT")
        void un_enseignant_garde_l_acces_a_ses_routes() throws Exception {
            mvc.perform(get("/api/cours")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(username = ADMINISTRATEUR, roles = "ENSEIGNANT")
        void le_role_enregistre_en_base_fait_foi_meme_si_la_session_dit_enseignant() throws Exception {
            mvc.perform(get("/api/cours"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("Action non autorisée."));
        }

        @Test
        void un_visiteur_non_connecte_recoit_toujours_401() throws Exception {
            mvc.perform(get("/api/cours")).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/admin/fichiers/orphelins")).andExpect(status().isUnauthorized());
        }
    }

    /** Avec {@code SECURITE_OUVERTE=true}, le compte de développement est un administrateur : 403 aussi. */
    @Nested
    @SpringBootTest(properties = {"quizzard.securite.ouverte=true",
            "quizzard.dev.identifiant-enseignant=" + ADMINISTRATEUR})
    @AutoConfigureMockMvc
    @Import(TestcontainersConfiguration.class)
    class SecuriteOuverte {

        @Autowired
        MockMvc mvc;

        @Autowired
        JdbcClient jdbc;

        @BeforeEach
        void comptes() {
            creerComptes(jdbc);
        }

        @Test
        void un_administrateur_de_developpement_sur_une_route_enseignant_recoit_403() throws Exception {
            mvc.perform(get("/api/cours"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("Action non autorisée."));
        }
    }
}

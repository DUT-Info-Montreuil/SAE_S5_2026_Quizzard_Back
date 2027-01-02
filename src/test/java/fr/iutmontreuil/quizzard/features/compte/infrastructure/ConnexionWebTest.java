package fr.iutmontreuil.quizzard.features.compte.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC1 de bout en bout, comme le front : jeton CSRF, connexion, profil, déconnexion, avec une vraie session (pas de
 * {@code @WithMockUser} ni de jeton CSRF simulé). Chaque test d'échec a son propre identifiant : la limite de
 * tentatives est gardée en mémoire pour toute la classe.
 */
@SpringBootTest(properties = "quizzard.comptes-provisoires="
        + "web.prof|ENSEIGNANT|Ada|Lovelace|secret-prof;web.admin|ADMINISTRATEUR|Alan|Turing|secret-admin;"
        + "web.bloque|ENSEIGNANT|Grace|Hopper|secret-bloque")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class ConnexionWebTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private final MockHttpSession session = new MockHttpSession();

    private String jetonCsrf() throws Exception {
        String corps = mvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corps, "$.token");
    }

    private ResultActions connecter(String identifiant, String motDePasse) throws Exception {
        return envoyer("{\"identifiant\": \"" + identifiant + "\", \"motDePasse\": \"" + motDePasse + "\"}");
    }

    private ResultActions envoyer(String corps) throws Exception {
        return mvc.perform(post("/api/auth/connexion").session(session).header("X-XSRF-TOKEN", jetonCsrf())
                // MockMvc annonce une session invalide : Spring Security ne renouvellerait pas son identifiant.
                .with(requete -> {
                    requete.setRequestedSessionIdValid(true);
                    return requete;
                })
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    @Test
    void un_enseignant_se_connecte_lit_son_profil_et_accede_a_ses_cours() throws Exception {
        connecter("web.prof", "secret-prof")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idEnseignant").isNumber())
                .andExpect(jsonPath("$.nom").value("Lovelace"))
                .andExpect(jsonPath("$.prenom").value("Ada"))
                .andExpect(jsonPath("$.role").value("ENSEIGNANT"))
                .andExpect(jsonPath("$.length()").value(4));

        mvc.perform(get("/api/auth/moi").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Lovelace"))
                .andExpect(jsonPath("$.role").value("ENSEIGNANT"));
        mvc.perform(get("/api/cours").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/fichiers/orphelins").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void un_administrateur_lit_son_profil_mais_n_ouvre_pas_l_espace_enseignant() throws Exception {
        connecter("web.admin", "secret-admin")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMINISTRATEUR"));

        mvc.perform(get("/api/auth/moi").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/cours").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void la_connexion_change_l_identifiant_de_session_et_le_jeton_csrf() throws Exception {
        String jetonAvant = jetonCsrf();
        String sessionAvant = session.getId();

        connecter("web.prof", "secret-prof").andExpect(status().isOk());

        assertThat(session.getId()).isNotEqualTo(sessionAvant);
        mvc.perform(post("/api/auth/deconnexion").session(session).header("X-XSRF-TOKEN", jetonAvant))
                .andExpect(status().isForbidden());
    }

    @Test
    void la_deconnexion_ferme_la_session() throws Exception {
        connecter("web.prof", "secret-prof").andExpect(status().isOk());

        mvc.perform(post("/api/auth/deconnexion").session(session).header("X-XSRF-TOKEN", jetonCsrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/auth/moi")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/deconnexion")).andExpect(status().isUnauthorized());
    }

    @Test
    void un_mot_de_passe_faux_et_un_compte_inconnu_recoivent_la_meme_reponse(CapturedOutput sortie) throws Exception {
        for (String identifiant : new String[] {"web.prof", "web.inconnu"}) {
            connecter(identifiant, "mot-de-passe-faux")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value(
                            "Identifiant ou mot de passe incorrect. Vérifiez vos informations et réessayez."))
                    .andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"))
                    .andExpect(jsonPath("$.request_id").isNotEmpty())
                    .andExpect(jsonPath("$.champs").doesNotExist());
        }
        mvc.perform(get("/api/auth/moi").session(session)).andExpect(status().isUnauthorized());
        assertThat(sortie.getOut()).contains("connexion_refusee")
                .doesNotContain("mot-de-passe-faux").doesNotContain("web.inconnu");
    }

    @Test
    void cinq_echecs_bloquent_l_identifiant_meme_avec_le_bon_mot_de_passe() throws Exception {
        for (int i = 0; i < 5; i++) {
            connecter("web.bloque", "faux").andExpect(status().isUnauthorized());
        }

        connecter("WEB.bloque", "secret-bloque")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TENTATIVES_DEPASSEES"))
                .andExpect(jsonPath("$.error").value(
                        "Trop de tentatives de connexion. Réessayez dans quelques minutes."));
    }

    @Test
    void un_champ_absent_ou_vide_renvoie_400() throws Exception {
        for (String corps : new String[] {"{}", "{\"identifiant\": \" \", \"motDePasse\": \"\"}"}) {
            envoyer(corps)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                    .andExpect(jsonPath("$.champs.identifiant").value("L'identifiant est obligatoire."))
                    .andExpect(jsonPath("$.champs.motDePasse").value("Le mot de passe est obligatoire."));
        }
    }

    /** 403 et non 401 : le front redemande un jeton et rejoue, au lieu d'afficher « mot de passe incorrect ». */
    @Test
    void une_connexion_sans_jeton_csrf_renvoie_403() throws Exception {
        mvc.perform(post("/api/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifiant\": \"web.prof\", \"motDePasse\": \"secret-prof\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void une_connexion_est_journalisee_avec_son_acteur_sans_mot_de_passe() throws Exception {
        connecter("web.prof", "secret-prof").andExpect(status().isOk());

        Map<String, Object> ligne = jdbc.sql("""
                        SELECT acteur, cible, details, (SELECT id_enseignant FROM enseignant
                                                         WHERE identifiant_ldap = 'web.prof') AS id
                          FROM journal_evenement WHERE type_action = 'connexion' AND acteur = 'web.prof'
                         ORDER BY id_evenement DESC LIMIT 1
                        """)
                .query().singleRow();
        assertThat(ligne.get("cible")).isEqualTo(ligne.get("id").toString());
        assertThat((String) ligne.get("details")).doesNotContain("secret-prof");
    }
}

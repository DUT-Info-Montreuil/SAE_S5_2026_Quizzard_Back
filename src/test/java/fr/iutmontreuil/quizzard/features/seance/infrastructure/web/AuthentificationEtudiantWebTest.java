package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.seance.FixturesSeance;
import fr.iutmontreuil.quizzard.features.seance.FixturesSeance.Seance;
import fr.iutmontreuil.quizzard.features.seance.application.dto.CompteAnnuaire;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireInjoignableException;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireLdap;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.JetonParticipant;
import jakarta.servlet.http.Cookie;

/**
 * UC15 de bout en bout (contrôleurs, cas d'usage, base PostgreSQL), avec un annuaire simulé : statuts, codes d'erreur,
 * reprise, concurrence, journal et absence de donnée personnelle dans les logs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthentificationEtudiantWebTest {

    private static final String MOT_DE_PASSE = "mot-de-passe-tres-secret";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @MockitoBean
    AnnuaireLdap annuaire;

    FixturesSeance fixtures;
    Seance seance;

    @BeforeEach
    void preparer() {
        fixtures = new FixturesSeance(jdbc);
        seance = fixtures.creerSeance(EtatSession.EN_COURS, true);
        when(annuaire.authentifier(any(), any())).thenReturn(Optional.of(
                new CompteAnnuaire(IdentifiantIut.de("adupont"), "Dupont", "Alice", true)));
    }

    @AfterEach
    void nettoyer() {
        jdbc.sql("DELETE FROM journal_evenement WHERE cible = :id").param("id", seance.idSession().toString())
                .update();
        fixtures.nettoyer();
    }

    // ---- POST …/participants/ldap ----

    @Test
    void la_connexion_donne_201_un_jeton_et_enregistre_l_identite_sans_rien_ecrire_dans_les_logs(CapturedOutput logs)
            throws Exception {
        String corps = connecter("ADupont", "Capybara")
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.jeton").value(matchesPattern("[A-Za-z0-9_-]{43}")))
                .andExpect(jsonPath("$.pseudonyme").value("Capybara"))
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> participant = participant();
        assertThat(participant).containsEntry("identifiant_ldap", "adupont").containsEntry("nom", "Dupont")
                .containsEntry("prenom", "Alice").containsEntry("identite_verifiee", true)
                .containsEntry("jeton_reconnexion", JetonParticipant.empreinte(JsonPath.read(corps, "$.jeton")));

        Map<String, Object> trace = trace("etudiant_connecte");
        assertThat(trace).containsEntry("acteur", "adupont");
        assertThat((String) trace.get("details")).contains("\"reprise\":false").doesNotContain("adupont");
        assertThat(logs.getAll()).contains("etudiant_connecte").doesNotContainIgnoringCase("adupont")
                .doesNotContain("Dupont").doesNotContain("Capybara").doesNotContain(MOT_DE_PASSE);
    }

    @Test
    void la_reprise_remplace_le_jeton_sans_toucher_au_score_ni_au_pseudonyme() throws Exception {
        String premier = JsonPath.read(connecter("adupont", "Capybara").andReturn().getResponse()
                .getContentAsString(), "$.jeton");
        jdbc.sql("UPDATE participant SET score_total = 950 WHERE id_session = :id").param("id", seance.idSession())
                .update();

        String second = JsonPath.read(connecter("adupont", "Autre").andExpect(status().isCreated())
                .andExpect(jsonPath("$.pseudonyme").value("Capybara"))
                .andReturn().getResponse().getContentAsString(), "$.jeton");

        assertThat(participant()).containsEntry("score_total", 950).containsEntry("pseudonyme", "Capybara");
        lireEtat(premier).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("JETON_INVALIDE"));
        lireEtat(second).andExpect(status().isOk());
    }

    @Test
    void deux_connexions_simultanees_du_meme_compte_donnent_un_seul_participant() throws Exception {
        List<Callable<Integer>> appels = IntStream.range(0, 8).<Callable<Integer>>mapToObj(i ->
                () -> connecter("adupont", null).andReturn().getResponse().getStatus()).toList();

        // 5 au plus en même temps : chaque essai compte tant que l'annuaire n'a pas répondu.
        try (var executeur = Executors.newFixedThreadPool(5)) {
            for (var reponse : executeur.invokeAll(appels)) {
                assertThat(reponse.get()).isEqualTo(201);
            }
        }

        assertThat(nombreDeParticipants()).isEqualTo(1);
    }

    @Test
    void le_meme_appareil_fait_entrer_trois_comptes_au_plus_mais_chacun_peut_reprendre_sa_place() throws Exception {
        Cookie appareil = new Cookie(CookieAppareil.NOM, UUID.randomUUID().toString());
        for (String compte : List.of("adupont", "bmartin", "cdurand")) {
            connecterDepuis(appareil, compte).andExpect(status().isCreated());
        }

        connecterDepuis(appareil, "dpetit").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TROP_D_ENTREES"));
        connecterDepuis(appareil, "adupont").andExpect(status().isCreated());
        assertThat(nombreDeParticipants()).isEqualTo(3);
    }

    private ResultActions connecterDepuis(Cookie appareil, String identifiant) throws Exception {
        when(annuaire.authentifier(any(), any())).thenReturn(Optional.of(
                new CompteAnnuaire(IdentifiantIut.de(identifiant), "Nom", "Prenom", true)));
        return mvc.perform(post("/api/public/sessions/{code}/participants/ldap", seance.codeAcces()).cookie(appareil)
                .contentType(MediaType.APPLICATION_JSON).content(corpsConnexion(identifiant, null)));
    }

    @Test
    void un_compte_refuse_donne_401_puis_429_apres_cinq_echecs() throws Exception {
        when(annuaire.authentifier(any(), any())).thenReturn(Optional.empty());
        for (int i = 0; i < 5; i++) {
            connecter("inconnu", null).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("IDENTIFIANTS_REFUSES"))
                    .andExpect(jsonPath("$.error").value(
                            "Connexion refusée : vérifie ton identifiant et ton mot de passe étudiant."));
        }

        connecter("inconnu", null).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TROP_DE_TENTATIVES"))
                .andExpect(jsonPath("$.error").value("Trop d'essais : attends une minute avant de réessayer."));
        assertThat(nombreDeParticipants()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"identifiant\":\"\",\"motDePasse\":\"x\"}",
            "{\"identifiant\":\"adupont\",\"motDePasse\":\"\"}",
            "{\"identifiant\":\"adupont\"}",
            "{\"identifiant\":\"adupont\",\"motDePasse\":\"x\",\"pseudonyme\":\"Le petit\"}",
            "pas du json"})
    void un_corps_mal_forme_donne_400_sans_appeler_l_annuaire(String corps) throws Exception {
        envoyer("ldap", corps).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));

        verify(annuaire, never()).authentifier(any(), any());
    }

    @Test
    void un_identifiant_mal_forme_donne_422() throws Exception {
        connecter("adupont)(uid=*", null).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDENTITE_INVALIDE"))
                .andExpect(jsonPath("$.error").value("Vérifie ton identifiant."));
    }

    @Test
    void un_quiz_non_note_donne_409_et_un_code_inconnu_404() throws Exception {
        Seance nonNotee = fixtures.creerSeance(EtatSession.EN_COURS, false);

        mvc.perform(post("/api/public/sessions/{code}/participants/ldap", nonNotee.codeAcces())
                        .contentType(MediaType.APPLICATION_JSON).content(corpsConnexion("adupont", null)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("QUIZ_NON_NOTE"));
        mvc.perform(post("/api/public/sessions/inconnu/participants/ldap")
                        .contentType(MediaType.APPLICATION_JSON).content(corpsConnexion("adupont", null)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value(
                        "Ce quiz n'existe pas : vérifie le lien ou scanne à nouveau le QR code."));
    }

    // ---- Annuaire en panne, autorisation et entrée de secours ----

    @Test
    void l_enseignant_autorise_l_entree_de_secours_quand_l_annuaire_ne_repond_pas() throws Exception {
        when(annuaire.authentifier(any(), any())).thenThrow(new AnnuaireInjoignableException());
        connecter("adupont", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ANNUAIRE_INDISPONIBLE"));
        secourir().andExpect(status().isConflict()).andExpect(jsonPath("$.error").value(
                "Ce quiz est noté : connecte-toi avec ton compte IUT."));

        autoriser("{\"autorise\":true}").andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.identiteNonVerifieeAutorisee").value(true));
        autoriser("{\"autorise\":true}").andExpect(status().isOk());

        connecter("adupont", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ENTREE_NON_VERIFIEE"));
        secourir().andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.pseudonyme").value("Joueur1"));
        secourir().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DEJA_PRESENT"));

        assertThat(participant()).containsEntry("identifiant_ldap", "bmartin").containsEntry("nom", "Martin")
                .containsEntry("prenom", null).containsEntry("identite_verifiee", false);
        assertThat(trace("etudiant_entre_non_verifie")).containsEntry("acteur", "bmartin");
        // Une seule trace : renvoyer la même valeur ne change rien.
        assertThat(trace("mode_non_verifie_modifie")).containsEntry("acteur", enseignant());
    }

    @Test
    void l_entree_de_secours_est_refusee_des_que_l_annuaire_repond() throws Exception {
        autoriser("{\"autorise\":true}");
        when(annuaire.estDisponible()).thenReturn(true);

        secourir().andExpect(status().isConflict());
        assertThat(nombreDeParticipants()).isZero();
    }

    @Test
    void l_autorisation_exige_une_valeur_le_jeton_csrf_et_l_enseignant_proprietaire() throws Exception {
        autoriser("{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));

        String route = "/api/sessions/" + seance.idSession() + "/identites-non-verifiees";
        mvc.perform(post(route).with(user(enseignant()).roles("ENSEIGNANT"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"autorise\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(route).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"autorise\":true}"))
                .andExpect(status().isUnauthorized());
        Seance autre = fixtures.creerSeance(EtatSession.EN_COURS, true);
        mvc.perform(post(route).with(csrf()).with(user(enseignant(autre)).roles("ENSEIGNANT"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"autorise\":true}"))
                .andExpect(status().isForbidden());
    }

    private ResultActions connecter(String identifiant, String pseudonyme) throws Exception {
        return envoyer("ldap", corpsConnexion(identifiant, pseudonyme));
    }

    private static String corpsConnexion(String identifiant, String pseudonyme) {
        return "{\"identifiant\":\"" + identifiant + "\",\"motDePasse\":\"" + MOT_DE_PASSE + "\",\"pseudonyme\":"
                + (pseudonyme == null ? "null" : "\"" + pseudonyme + "\"") + "}";
    }

    private ResultActions secourir() throws Exception {
        return envoyer("non-verifie", "{\"identifiant\":\"BMartin\",\"nom\":\"Martin\",\"pseudonyme\":\"\"}");
    }

    private ResultActions envoyer(String route, String corps) throws Exception {
        return mvc.perform(post("/api/public/sessions/{code}/participants/" + route, seance.codeAcces())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private ResultActions autoriser(String corps) throws Exception {
        return mvc.perform(post("/api/sessions/{id}/identites-non-verifiees", seance.idSession()).with(csrf())
                .with(user(enseignant()).roles("ENSEIGNANT"))
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private ResultActions lireEtat(String jeton) throws Exception {
        return mvc.perform(get("/api/public/sessions/{code}/etat", seance.codeAcces())
                .header("X-Jeton-Participant", jeton));
    }

    private String enseignant() {
        return enseignant(seance);
    }

    private String enseignant(Seance cible) {
        return jdbc.sql("""
                        SELECT e.identifiant_ldap FROM quiz q JOIN cours c ON c.id_cours = q.id_cours
                          JOIN enseignant e ON e.id_enseignant = c.id_enseignant WHERE q.id_quiz = :id
                        """).param("id", cible.idQuiz()).query(String.class).single();
    }

    private Map<String, Object> participant() {
        return jdbc.sql("SELECT * FROM participant WHERE id_session = :id").param("id", seance.idSession()).query()
                .singleRow();
    }

    private int nombreDeParticipants() {
        return jdbc.sql("SELECT count(*) FROM participant WHERE id_session = :id").param("id", seance.idSession())
                .query(Integer.class).single();
    }

    private Map<String, Object> trace(String action) {
        return jdbc.sql("SELECT * FROM journal_evenement WHERE type_action = :action AND cible = :cible")
                .param("action", action).param("cible", seance.idSession().toString()).query().singleRow();
    }
}

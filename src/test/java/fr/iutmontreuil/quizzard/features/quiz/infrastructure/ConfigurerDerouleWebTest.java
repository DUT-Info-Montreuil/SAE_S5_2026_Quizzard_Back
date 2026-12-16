package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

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
 * UC14 de bout en bout sur PostgreSQL (sécurité fermée) : {@code GET} et {@code PUT /api/quiz/{idQuiz}/deroule}. La
 * connexion (UC1) n'existe pas encore : l'enseignant connecté est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/deroule-a-configurer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class ConfigurerDerouleWebTest {

    private static final String DEROULE_VALIDE = """
            {"estNote": false, "passageAutomatique": true, "delaiPassageAutoSec": 15,
             "affichageCours": "AUSSI_ETUDIANTS",
             "ecransParQuestion": [
               {"idQuestion": 1401, "ecrans": [
                 {"typeEcran": "REPARTITION", "rang": 1, "delaiApresClotureSec": 0,
                  "parametres": {"afficherPourcentages": false}},
                 {"typeEcran": "CLASSEMENT", "rang": 2, "delaiApresClotureSec": 6}]}]}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions configurer(long idQuiz, String corps) throws Exception {
        return mvc.perform(put("/api/quiz/" + idQuiz + "/deroule").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    /** Colonnes du déroulé en base : {@code estNote|passageAutomatique|delai|affichage}. */
    private String derouleEnBase(long idQuiz) {
        return jdbc.sql("""
                        SELECT est_note || '|' || passage_automatique || '|'
                               || coalesce(delai_passage_auto_sec::text, 'null') || '|' || affichage_cours
                          FROM quiz WHERE id_quiz = :id
                        """).param("id", idQuiz).query(String.class).single();
    }

    /** Écrans d'une question en base, par rang : {@code type:rang:delai:parametres}. */
    private List<String> ecransEnBase(long idQuestion) {
        return jdbc.sql("""
                        SELECT type_ecran || ':' || rang || ':' || delai_apres_cloture_sec || ':'
                               || coalesce(parametres::text, 'null')
                          FROM ecran_intermediaire WHERE id_question = :id ORDER BY rang
                        """).param("id", idQuestion).query(String.class).list();
    }

    private long journalise(String typeAction) {
        return jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = :type")
                .param("type", typeAction).query(Long.class).single();
    }

    @Test
    void la_lecture_renvoie_le_deroule_et_les_ecrans_des_questions_non_archivees() throws Exception {
        mvc.perform(get("/api/quiz/1400/deroule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuiz").value(1400))
                .andExpect(jsonPath("$.estNote").value(false))
                .andExpect(jsonPath("$.passageAutomatique").value(false))
                .andExpect(jsonPath("$.delaiPassageAutoSec").doesNotExist())
                .andExpect(jsonPath("$.affichageCours").value("PROJETE_SEUL"))
                .andExpect(jsonPath("$.modifiable").value(true))
                .andExpect(jsonPath("$.modeModifie").value(false))
                .andExpect(jsonPath("$.ecransParQuestion.length()").value(2))
                .andExpect(jsonPath("$.ecransParQuestion[0].idQuestion").value(1400))
                .andExpect(jsonPath("$.ecransParQuestion[0].ecrans[1].typeEcran").value("CLASSEMENT"))
                .andExpect(jsonPath("$.ecransParQuestion[0].ecrans[1].delaiApresClotureSec").value(5))
                .andExpect(jsonPath("$.ecransParQuestion[0].ecrans[1].parametres.nbLignes").value(8))
                .andExpect(jsonPath("$.ecransParQuestion[1].idQuestion").value(1401))
                .andExpect(jsonPath("$.ecransParQuestion[1].ecrans").isEmpty());
    }

    @Test
    void un_quiz_en_seance_se_lit_mais_n_est_pas_modifiable() throws Exception {
        mvc.perform(get("/api/quiz/1401/deroule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modifiable").value(false));
    }

    @Test
    void le_deroule_est_enregistre_et_les_autres_questions_gardent_leurs_ecrans() throws Exception {
        configurer(1400, DEROULE_VALIDE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passageAutomatique").value(true))
                .andExpect(jsonPath("$.delaiPassageAutoSec").value(15))
                .andExpect(jsonPath("$.affichageCours").value("AUSSI_ETUDIANTS"))
                .andExpect(jsonPath("$.modeModifie").value(false))
                .andExpect(jsonPath("$.ecransParQuestion.length()").value(1))
                .andExpect(jsonPath("$.ecransParQuestion[0].idQuestion").value(1401))
                .andExpect(jsonPath("$.ecransParQuestion[0].ecrans[0].parametres.afficherPourcentages")
                        .value(false))
                .andExpect(jsonPath("$.ecransParQuestion[0].ecrans[1].parametres.nbLignes").value(5));

        assertThat(derouleEnBase(1400)).isEqualTo("false|true|15|AUSSI_ETUDIANTS");
        assertThat(ecransEnBase(1401)).containsExactly(
                "REPARTITION:1:0:{\"afficherPourcentages\": false}",
                "CLASSEMENT:2:6:{\"nbLignes\": 5}");
        assertThat(ecransEnBase(1400)).containsExactly("BONNE_REPONSE:1:0:{}", "CLASSEMENT:2:5:{\"nbLignes\": 8}");
        assertThat(journalise("mode_quiz_modifie")).isZero();
        assertThat(journalise("deroule_parametre")).as("tracé dans les logs seulement").isZero();
    }

    @Test
    void la_route_est_idempotente_et_ne_reecrit_pas_des_ecrans_inchanges() throws Exception {
        configurer(1400, DEROULE_VALIDE).andExpect(status().isOk());
        List<Long> ids = jdbc.sql("SELECT id_ecran FROM ecran_intermediaire WHERE id_question = 1401 ORDER BY rang")
                .query(Long.class).list();

        configurer(1400, DEROULE_VALIDE).andExpect(status().isOk());

        assertThat(jdbc.sql("SELECT id_ecran FROM ecran_intermediaire WHERE id_question = 1401 ORDER BY rang")
                .query(Long.class).list()).isEqualTo(ids);
        assertThat(derouleEnBase(1400)).isEqualTo("false|true|15|AUSSI_ETUDIANTS");
    }

    @Test
    void une_liste_vide_retire_les_ecrans_de_la_question() throws Exception {
        configurer(1400, """
                {"estNote": false, "passageAutomatique": false, "affichageCours": "PROJETE_SEUL",
                 "ecransParQuestion": [{"idQuestion": 1400, "ecrans": []}]}
                """).andExpect(status().isOk());

        assertThat(ecransEnBase(1400)).isEmpty();
    }

    @Test
    void le_changement_de_mode_est_journalise_comme_action_sensible() throws Exception {
        configurer(1400, """
                {"estNote": true, "passageAutomatique": false, "delaiPassageAutoSec": null,
                 "affichageCours": "PROJETE_SEUL"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estNote").value(true))
                .andExpect(jsonPath("$.modeModifie").value(true))
                .andExpect(jsonPath("$.ecransParQuestion").isEmpty());

        assertThat(derouleEnBase(1400)).isEqualTo("true|false|null|PROJETE_SEUL");
        assertThat(jdbc.sql("SELECT cible FROM journal_evenement WHERE type_action = 'mode_quiz_modifie'")
                .query(String.class).list()).containsExactly("1400");
    }

    @Test
    void un_quiz_deja_joue_reste_configurable_et_garde_le_mode_de_ses_seances() throws Exception {
        configurer(1406, """
                {"estNote": false, "passageAutomatique": false, "affichageCours": "PROJETE_SEUL"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.modeModifie").value(true));

        assertThat(jdbc.sql("SELECT est_notee FROM session_quiz WHERE id_session = 1402")
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void un_quiz_inexistant_archive_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idQuiz : new long[] {9999, 1403, 1404, 1405}) {
            configurer(idQuiz, DEROULE_VALIDE)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUIZ_INTROUVABLE"))
                    .andExpect(jsonPath("$.error").value("Quiz introuvable : rechargez l'éditeur."));
            mvc.perform(get("/api/quiz/" + idQuiz + "/deroule")).andExpect(status().isNotFound());
        }
        assertThat(derouleEnBase(1405)).isEqualTo("false|false|null|PROJETE_SEUL");
    }

    @Test
    void un_quiz_en_seance_ou_dont_la_seance_est_preparee_refuse_la_configuration() throws Exception {
        for (long idQuiz : new long[] {1401, 1402}) {
            configurer(idQuiz, """
                    {"estNote": true, "passageAutomatique": false, "affichageCours": "PROJETE_SEUL"}
                    """)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("QUIZ_EN_SEANCE"));
            assertThat(derouleEnBase(idQuiz)).isEqualTo("false|false|null|PROJETE_SEUL");
        }
    }

    @Test
    void un_delai_de_passage_invalide_est_refuse_sur_son_champ() throws Exception {
        configurer(1400, """
                {"estNote": false, "passageAutomatique": true, "delaiPassageAutoSec": 61,
                 "affichageCours": "PROJETE_SEUL"}
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("DEROULE_INVALIDE"))
                .andExpect(jsonPath("$.champs.delaiPassageAutoSec").value("Le délai de passage va de 3 à 60 s."));
        configurer(1400, """
                {"estNote": false, "passageAutomatique": false, "delaiPassageAutoSec": 10,
                 "affichageCours": "PROJETE_SEUL"}
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("DEROULE_INVALIDE"))
                .andExpect(jsonPath("$.champs.delaiPassageAutoSec").value("Le délai de passage va de 3 à 60 s."));
        configurer(1400, """
                {"estNote": false, "passageAutomatique": false, "affichageCours": "TELEPHONES"}
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.champs.affichageCours").value("Le délai de passage va de 3 à 60 s."));

        assertThat(derouleEnBase(1400)).isEqualTo("false|false|null|PROJETE_SEUL");
    }

    @Test
    void des_ecrans_invalides_sont_refuses_sur_le_chemin_de_la_valeur_sans_rien_ecrire() throws Exception {
        configurer(1400, """
                {"estNote": true, "passageAutomatique": false, "affichageCours": "PROJETE_SEUL",
                 "ecransParQuestion": [
                   {"idQuestion": 1401, "ecrans": []},
                   {"idQuestion": 1400, "ecrans": [
                     {"typeEcran": "CLASSEMENT", "rang": 1, "delaiApresClotureSec": 0,
                      "parametres": {"nbLignes": 50}}]}]}
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ECRANS_INVALIDES"))
                .andExpect(jsonPath("$.error").value("Écrans intermédiaires invalides : vérifiez l'ordre et les délais."))
                .andExpect(jsonPath("$.champs['ecransParQuestion[1].ecrans[0].parametres.nbLignes']").exists());

        assertThat(derouleEnBase(1400)).as("tout ou rien").isEqualTo("false|false|null|PROJETE_SEUL");
        assertThat(ecransEnBase(1400)).hasSize(2);
    }

    @Test
    void une_question_d_un_autre_quiz_ou_archivee_repond_404() throws Exception {
        for (long idQuestion : new long[] {1402, 1405, 9999}) {
            configurer(1400, """
                    {"estNote": false, "passageAutomatique": false, "affichageCours": "PROJETE_SEUL",
                     "ecransParQuestion": [{"idQuestion": %d, "ecrans": []}]}
                    """.formatted(idQuestion))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"));
        }
        assertThat(ecransEnBase(1402)).hasSize(1);
    }

    @Test
    void un_passage_automatique_trop_court_pour_le_dernier_ecran_est_refuse() throws Exception {
        configurer(1400, """
                {"estNote": false, "passageAutomatique": true, "delaiPassageAutoSec": 7,
                 "affichageCours": "PROJETE_SEUL"}
                """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("DEROULE_INCOHERENT"))
                .andExpect(jsonPath("$.champs.delaiPassageAutoSec").value(
                        "Le passage automatique doit laisser 3 s au dernier écran (au moins 8 s)."));
    }

    @Test
    void un_champ_obligatoire_absent_est_refuse_avec_requete_invalide() throws Exception {
        configurer(1400, """
                {"passageAutomatique": false, "affichageCours": "PROJETE_SEUL",
                 "ecransParQuestion": [{"idQuestion": 1400, "ecrans": [{"typeEcran": "BONNE_REPONSE", "rang": 1}]}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                .andExpect(jsonPath("$.champs.estNote").exists())
                .andExpect(jsonPath("$.champs['ecransParQuestion[0].ecrans[0].delaiApresClotureSec']").exists());
    }

    @Test
    void une_valeur_du_mauvais_type_ou_un_json_illisible_repond_400_requete_invalide() throws Exception {
        for (String corps : new String[] {
                """
                {"estNote": "oui", "passageAutomatique": false, "affichageCours": "PROJETE_SEUL"}
                """,
                """
                {"estNote": false, "passageAutomatique": true, "delaiPassageAutoSec": 7.5,
                 "affichageCours": "PROJETE_SEUL"}
                """,
                "{\"estNote\": false,"}) {
            configurer(1400, corps)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                    .andExpect(jsonPath("$.error").value("Certaines valeurs sont invalides."));
        }
        assertThat(derouleEnBase(1400)).isEqualTo("false|false|null|PROJETE_SEUL");
    }

    @Test
    void sans_connexion_les_routes_repondent_401() throws Exception {
        mvc.perform(get("/api/quiz/1400/deroule").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/quiz/1400/deroule").with(csrf()).with(anonymous())
                        .contentType(MediaType.APPLICATION_JSON).content(DEROULE_VALIDE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sans_jeton_csrf_l_enregistrement_est_refuse() throws Exception {
        mvc.perform(put("/api/quiz/1400/deroule").contentType(MediaType.APPLICATION_JSON).content(DEROULE_VALIDE))
                .andExpect(status().isForbidden());
        assertThat(derouleEnBase(1400)).isEqualTo("false|false|null|PROJETE_SEUL");
    }
}

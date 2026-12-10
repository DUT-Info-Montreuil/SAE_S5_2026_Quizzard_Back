package fr.iutmontreuil.quizzard.features.resultat.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC17 de bout en bout sur PostgreSQL (sécurité fermée) : historique des séances d'un cours et résultats détaillés
 * d'une séance. La connexion (UC1) n'existe pas encore : l'enseignant connecté est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/resultat/resultats-seance.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
@ExtendWith(OutputCaptureExtension.class)
class ConsulterResultatsSeanceWebTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions seances(Object idCours) throws Exception {
        return mvc.perform(get("/api/cours/" + idCours + "/sessions"));
    }

    private ResultActions resultats(Object idSession) throws Exception {
        return mvc.perform(get("/api/sessions/" + idSession + "/resultats"));
    }

    @Test
    void l_historique_liste_les_seances_terminees_du_cours_archive_les_plus_recentes_d_abord() throws Exception {
        seances(5000)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                // La séance en cours 5002 n'y figure pas.
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].idSession").value(5001))
                .andExpect(jsonPath("$[0].dateCloture", startsWith("2026-10-08T09:05:00")))
                .andExpect(jsonPath("$[0].idQuiz").value(5001))
                .andExpect(jsonPath("$[0].titreQuiz").value("Quiz d'échauffement"))
                .andExpect(jsonPath("$[0].estNote").value(false))
                .andExpect(jsonPath("$[0].nbParticipants").value(1))
                .andExpect(jsonPath("$[1].idSession").value(5000))
                .andExpect(jsonPath("$[1].titreQuiz").value("Quiz réseaux"))
                .andExpect(jsonPath("$[1].estNote").value(true))
                .andExpect(jsonPath("$[1].nbParticipants").value(3));
    }

    @Test
    void un_cours_sans_seance_terminee_renvoie_un_tableau_vide() throws Exception {
        seances(5002).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void un_cours_inconnu_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idCours : new long[] {5001, 9999}) {
            seances(idCours)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("COURS_INTROUVABLE"))
                    .andExpect(jsonPath("$.error").value("Cours introuvable."));
        }
    }

    @Test
    void les_resultats_d_une_seance_notee_donnent_le_detail_par_question_et_par_participant() throws Exception {
        resultats(5000)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.idSession").value(5000))
                .andExpect(jsonPath("$.titreQuiz").value("Quiz réseaux"))
                .andExpect(jsonPath("$.dateCloture", startsWith("2026-10-06T10:15:00")))
                .andExpect(jsonPath("$.estNote").value(true))
                .andExpect(jsonPath("$.nbQuestions").value(3))
                .andExpect(jsonPath("$.nbParticipants").value(3))
                .andExpect(jsonPath("$.nbReponsesAExaminer").value(1))
                .andExpect(jsonPath("$.synthese.reussiteMoyenne", closeTo(4.0 / 9, 1e-9)))
                .andExpect(jsonPath("$.synthese.scoreMoyen").value(1200))
                .andExpect(jsonPath("$.synthese.tempsMoyenMs").value(5429))
                // Ordre des pages ; la question ajoutée après la séance n'y est pas.
                .andExpect(jsonPath("$.questions", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].idQuestion").value(5001))
                .andExpect(jsonPath("$.questions[0].position").value(1))
                .andExpect(jsonPath("$.questions[0].enonce").value("Quel port pour HTTP ?"))
                .andExpect(jsonPath("$.questions[0].type").value("QCM"))
                .andExpect(jsonPath("$.questions[0].tauxReussite", closeTo(1.0 / 3, 1e-9)))
                .andExpect(jsonPath("$.questions[0].tempsMoyenMs").value(3000))
                .andExpect(jsonPath("$.questions[0].repartition", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].repartition[0].cle").value("A"))
                .andExpect(jsonPath("$.questions[0].repartition[0].libelle").value("80"))
                .andExpect(jsonPath("$.questions[0].repartition[0].nombre").value(1))
                .andExpect(jsonPath("$.questions[0].repartition[1].cle").value("B"))
                .andExpect(jsonPath("$.questions[0].repartition[1].nombre").value(1))
                .andExpect(jsonPath("$.questions[0].repartition[2].nombre").value(0))
                .andExpect(jsonPath("$.questions[0].repartition[0].estCorrecte").doesNotExist())
                .andExpect(jsonPath("$.questions[1].idQuestion").value(5002))
                .andExpect(jsonPath("$.questions[1].type").value("POINTS_A_RELIER"))
                .andExpect(jsonPath("$.questions[1].tauxReussite", closeTo(2.0 / 3, 1e-9)))
                .andExpect(jsonPath("$.questions[1].tempsMoyenMs").value(7000))
                .andExpect(jsonPath("$.questions[1].repartition[0].cle").value("TOUTES"))
                .andExpect(jsonPath("$.questions[1].repartition[0].nombre").value(1))
                .andExpect(jsonPath("$.questions[1].repartition[1].cle").value("PARTIEL"))
                .andExpect(jsonPath("$.questions[1].repartition[1].nombre").value(1))
                .andExpect(jsonPath("$.questions[1].repartition[2].cle").value("AUCUNE"))
                .andExpect(jsonPath("$.questions[1].repartition[2].nombre").value(1))
                .andExpect(jsonPath("$.questions[2].idQuestion").value(5000))
                .andExpect(jsonPath("$.questions[2].position").value(3))
                .andExpect(jsonPath("$.questions[2].tempsMoyenMs").value(5500))
                .andExpect(jsonPath("$.questions[2].repartition[0].cle").value("ACCEPTEES"))
                .andExpect(jsonPath("$.questions[2].repartition[0].nombre").value(1))
                .andExpect(jsonPath("$.questions[2].repartition[1].cle").value("A_EXAMINER"))
                .andExpect(jsonPath("$.questions[2].repartition[1].nombre").value(1))
                .andExpect(jsonPath("$.questions[2].repartition[2].cle").value("REFUSEES"))
                .andExpect(jsonPath("$.questions[2].repartition[2].nombre").value(0))
                // Égalité à 1 800 : même rang, affichés dans l'ordre alphabétique (Loutre a pourtant répondu plus vite) ;
                // le rang suivant est sauté : Renard est 3e (1, 1, 3).
                .andExpect(jsonPath("$.participants", hasSize(3)))
                .andExpect(jsonPath("$.participants[0].rang").value(1))
                .andExpect(jsonPath("$.participants[0].pseudonyme").value("Capybara"))
                .andExpect(jsonPath("$.participants[0].total").value(1800))
                .andExpect(jsonPath("$.participants[1].rang").value(1))
                .andExpect(jsonPath("$.participants[1].pseudonyme").value("Loutre"))
                .andExpect(jsonPath("$.participants[1].identite").value("Lou Martin (lmartin)"))
                .andExpect(jsonPath("$.participants[1].identiteVerifiee").value(true))
                .andExpect(jsonPath("$.participants[1].total").value(1800))
                .andExpect(jsonPath("$.participants[1].points[0].idQuestion").value(5001))
                .andExpect(jsonPath("$.participants[1].points[0].points").value(0))
                .andExpect(jsonPath("$.participants[1].points[2].points").value(1400))
                .andExpect(jsonPath("$.participants[2].rang").value(3))
                .andExpect(jsonPath("$.participants[2].pseudonyme").value("Renard"))
                .andExpect(jsonPath("$.participants[2].identiteVerifiee").value(false))
                .andExpect(jsonPath("$.participants[2].identite").doesNotExist())
                // Pas de réponse : 0, comme une réponse fausse.
                .andExpect(jsonPath("$.participants[2].points[0].points").value(0))
                .andExpect(jsonPath("$.participants[2].points[1].points").value(0));
    }

    @Test
    void modifier_une_question_jouee_ne_reordonne_pas_les_resultats_passes() throws Exception {
        // Effet de l'UC4 sur une question verrouillée : copie archivant l'originale, qui la remplace dans les pages.
        jdbc.sql("""
                INSERT INTO question (id_question, type, enonce, duree_sec, points_max, decroissance_temps,
                                      points_partiels, verrouillee, archivee, id_quiz)
                VALUES (5006, 'QCM', 'Quel port pour HTTPS ?', NULL, 1000, TRUE, FALSE, FALSE, FALSE, 5000)
                """).update();
        jdbc.sql("UPDATE question SET archivee = TRUE WHERE id_question = 5001").update();
        jdbc.sql("UPDATE page_inseree SET id_question = 5006 WHERE id_question = 5001 AND id_version = 5000")
                .update();

        resultats(5000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].idQuestion").value(5001))
                .andExpect(jsonPath("$.questions[0].position").value(1))
                .andExpect(jsonPath("$.questions[0].enonce").value("Quel port pour HTTP ?"))
                .andExpect(jsonPath("$.questions[1].idQuestion").value(5002))
                .andExpect(jsonPath("$.questions[1].position").value(2))
                .andExpect(jsonPath("$.questions[2].idQuestion").value(5000))
                .andExpect(jsonPath("$.questions[2].position").value(3));
    }

    @Test
    void la_repartition_d_un_qcm_donne_l_image_de_chaque_proposition_qui_en_a_une() throws Exception {
        jdbc.sql("""
                INSERT INTO image (id_image, nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur,
                                   empreinte, date_ajout, id_enseignant)
                VALUES (5000, 'port.png', 'images/port.png', 'image/png', 3, 600, 400, repeat('a', 64),
                        LOCALTIMESTAMP, 5000)
                """).update();
        jdbc.sql("UPDATE proposition SET id_image = 5000, libelle = '' WHERE id_proposition = 5001").update();

        resultats(5000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].repartition[0].image").doesNotExist())
                .andExpect(jsonPath("$.questions[0].repartition[1].libelle").value(""))
                .andExpect(jsonPath("$.questions[0].repartition[1].image.idImage").value(5000))
                .andExpect(jsonPath("$.questions[0].repartition[1].image.url").value("/api/images/5000"))
                .andExpect(jsonPath("$.questions[0].repartition[1].image.largeur").value(600))
                .andExpect(jsonPath("$.questions[0].repartition[1].nombre").value(1));
    }

    @Test
    void l_identite_n_est_jamais_envoyee_pour_une_seance_non_notee() throws Exception {
        resultats(5001)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estNote").value(false))
                .andExpect(jsonPath("$.participants[0].pseudonyme").value("Hibou"))
                .andExpect(jsonPath("$.participants[0].identite").doesNotExist())
                .andExpect(jsonPath("$.nbReponsesAExaminer").value(0));
    }

    @Test
    void une_seance_inconnue_d_un_autre_ou_non_terminee_est_refusee() throws Exception {
        resultats(9999)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEANCE_INTROUVABLE"))
                .andExpect(jsonPath("$.error").value("Cette séance n'existe pas ou a été supprimée."));
        resultats(5003)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Action non autorisée."));
        resultats(5002)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEANCE_NON_TERMINEE"))
                .andExpect(jsonPath("$.error").value("Cette séance n'est pas encore terminée."));
    }

    @Test
    void un_identifiant_mal_forme_repond_400() throws Exception {
        seances("abc").andExpect(status().isBadRequest());
        resultats("abc").andExpect(status().isBadRequest());
    }

    @Test
    void sans_connexion_les_routes_repondent_401() throws Exception {
        mvc.perform(get("/api/cours/5000/sessions").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sessions/5000/resultats").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    void la_consultation_n_ecrit_rien_et_ne_journalise_aucune_donnee_personnelle(CapturedOutput logs)
            throws Exception {
        resultats(5000).andExpect(status().isOk());
        seances(5000).andExpect(status().isOk());

        assertThat(jdbc.sql("SELECT count(*) FROM journal_evenement").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT sum(score_total) FROM participant WHERE id_session = 5000")
                .query(Long.class).single()).isEqualTo(3600L);
        assertThat(logs.getOut()).doesNotContain("Capybara", "Loutre", "Martin", "lmartin");
    }
}

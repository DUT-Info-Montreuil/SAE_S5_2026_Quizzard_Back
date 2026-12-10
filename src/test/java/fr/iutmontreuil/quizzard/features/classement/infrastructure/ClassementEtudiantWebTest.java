package fr.iutmontreuil.quizzard.features.classement.infrastructure;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC12, rang de l'étudiant (E9) de bout en bout sur PostgreSQL : route publique, jeton de participant, format des
 * erreurs. Sécurité fermée (réglage par défaut) : la route répond sans session ni jeton CSRF.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql({"/classement/seances-a-classer.sql", "/classement/etudiants-a-classer.sql"})
class ClassementEtudiantWebTest {

    private static final String MON_RANG = "/api/public/sessions/CLASSEMENT-EN-COURS/classement/moi";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    private ResultActions monRang(String route, String jeton) throws Exception {
        var requete = get(route);
        if (jeton != null) {
            requete.header("X-Jeton-Participant", jeton);
        }
        return mvc.perform(requete);
    }

    private ResultActions monRang(String jeton) throws Exception {
        return monRang(MON_RANG, jeton);
    }

    @Test
    void l_etudiant_recoit_sa_seule_ligne_a_la_derniere_question_close() throws Exception {
        monRang("jeton-bob")
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.position").value(2))
                .andExpect(jsonPath("$.rang").value(1))
                .andExpect(jsonPath("$.nombreParticipants").value(3))
                .andExpect(jsonPath("$.evolution").value(1))
                .andExpect(jsonPath("$.points").value(800))
                .andExpect(jsonPath("$.scoreTotal").value(1300))
                .andExpect(jsonPath("$.pseudonyme").doesNotExist())
                .andExpect(jsonPath("$.lignes").doesNotExist());
    }

    @Test
    void l_evolution_peut_etre_negative() throws Exception {
        monRang("jeton-alice")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rang").value(2))
                .andExpect(jsonPath("$.evolution").value(-1))
                .andExpect(jsonPath("$.points").value(0));
    }

    @Test
    void la_reponse_a_la_question_encore_ouverte_ne_compte_pas() throws Exception {
        // Chloé a déjà 1000 points à la question 3, ouverte : ils ne doivent rien révéler avant la clôture.
        monRang("jeton-chloe")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rang").value(3))
                .andExpect(jsonPath("$.points").value(900))
                .andExpect(jsonPath("$.scoreTotal").value(900));
    }

    @Test
    void une_fois_la_question_courante_close_elle_devient_la_derniere() throws Exception {
        jdbc.sql("UPDATE session_quiz SET echeance_question = NULL WHERE id_session = 5000").update();

        monRang("jeton-chloe")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(3))
                .andExpect(jsonPath("$.rang").value(1))
                .andExpect(jsonPath("$.evolution").value(2))
                .andExpect(jsonPath("$.points").value(1000))
                .andExpect(jsonPath("$.scoreTotal").value(1900));
    }

    @Test
    void avant_la_premiere_question_le_rang_est_nul() throws Exception {
        monRang("/api/public/sessions/CLASSEMENT-PREPAREE/classement/moi", "jeton-david")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(0))
                .andExpect(jsonPath("$.rang").value(nullValue()))
                .andExpect(jsonPath("$.nombreParticipants").value(1));
    }

    @Test
    void un_jeton_absent_ou_inconnu_est_refuse_avec_jeton_invalide() throws Exception {
        monRang(null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("JETON_INVALIDE"))
                .andExpect(jsonPath("$.error").value("Ta session a expiré, rejoins le quiz à nouveau."))
                .andExpect(jsonPath("$.request_id").isNotEmpty());
        monRang("jeton-inconnu")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("JETON_INVALIDE"));
    }

    @Test
    void un_jeton_d_une_autre_seance_est_refuse_comme_un_jeton_inconnu() throws Exception {
        monRang("jeton-eve")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("JETON_INVALIDE"));
    }

    @Test
    void une_seance_close_refuse_le_jeton() throws Exception {
        jdbc.sql("UPDATE session_quiz SET etat = 'CLOTUREE', echeance_question = NULL WHERE id_session = 5000")
                .update();

        monRang("jeton-bob")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("JETON_INVALIDE"));
    }

    @Test
    void un_code_inconnu_ou_trop_long_donne_404() throws Exception {
        monRang("/api/public/sessions/INCONNU/classement/moi", "jeton-bob")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_INTROUVABLE"))
                .andExpect(jsonPath("$.error").value("Ce quiz n'existe pas ou est terminé."));
        monRang("/api/public/sessions/" + "x".repeat(40) + "/classement/moi", "jeton-bob")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_INTROUVABLE"));
    }
}

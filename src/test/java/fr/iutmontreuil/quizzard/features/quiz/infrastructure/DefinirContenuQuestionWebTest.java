package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC4 de bout en bout sur PostgreSQL (sécurité fermée) : {@code GET} et {@code PUT /api/questions/{idQuestion}/contenu}
 * et {@code POST /api/motifs/test}. L'enseignant connecté est simulé par {@code @WithMockUser}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/questions-a-editer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class DefinirContenuQuestionWebTest {

    @TempDir
    static Path stockage;

    @DynamicPropertySource
    static void dossierDeStockage(DynamicPropertyRegistry proprietes) {
        proprietes.add("quizzard.stockage.dossier", stockage::toString);
    }

    private static final String QCM_COMPLET = """
            {"type": "QCM", "enonce": "Capitale de la France ?",
             "propositions": [{"libelle": "Paris", "estCorrecte": true}, {"libelle": "Lyon", "estCorrecte": false}]}
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void fichiersDesImages() throws IOException {
        Files.createDirectories(stockage.resolve("images"));
        for (String nom : List.of("orpheline.png", "jouee.png", "illustree.png")) {
            Files.write(stockage.resolve("images").resolve(nom), new byte[] {1, 2, 3});
        }
    }

    private ResultActions definir(long idQuestion, String corps) throws Exception {
        return mvc.perform(put("/api/questions/" + idQuestion + "/contenu").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private long compter(String sql, long id) {
        return jdbc.sql(sql).param("id", id).query(Long.class).single();
    }

    private Long imageDe(long idQuestion) {
        return jdbc.sql("SELECT id_image FROM image WHERE id_question = :id").param("id", idQuestion)
                .query(Long.class).optional().orElse(null);
    }

    @Test
    void un_qcm_complet_est_enregistre_et_renvoye_avec_ses_bonnes_reponses() throws Exception {
        definir(4000, QCM_COMPLET)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.idQuestion").value(4000))
                .andExpect(jsonPath("$.idQuestionRemplacee").doesNotExist())
                .andExpect(jsonPath("$.type").value("QCM"))
                .andExpect(jsonPath("$.enonce").value("Capitale de la France ?"))
                .andExpect(jsonPath("$.propositions.length()").value(2))
                .andExpect(jsonPath("$.propositions[0].libelle").value("Paris"))
                .andExpect(jsonPath("$.propositions[0].estCorrecte").value(true))
                .andExpect(jsonPath("$.propositions[0].rang").value(1))
                .andExpect(jsonPath("$.propositions[1].rang").value(2))
                .andExpect(jsonPath("$.propositions[0].idProposition").isNumber())
                .andExpect(jsonPath("$.paires").isEmpty())
                .andExpect(jsonPath("$.image").doesNotExist())
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.manques").isEmpty())
                .andExpect(jsonPath("$.pointsPartielsDesactives").value(false));

        assertThat(compter("SELECT count(*) FROM proposition WHERE id_question = :id", 4000)).isEqualTo(2);
        assertThat(jdbc.sql("SELECT enonce FROM question WHERE id_question = 4000").query(String.class).single())
                .isEqualTo("Capitale de la France ?");
    }

    @Test
    void une_proposition_peut_avoir_une_image_qui_n_illustre_pas_une_autre_question() throws Exception {
        definir(4000, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"propositions\": ["
                + "{\"libelle\": \"\", \"estCorrecte\": true, \"idImage\": 4000}, "
                + "{\"libelle\": \"Lyon\", \"estCorrecte\": false}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propositions[0].libelle").value(""))
                .andExpect(jsonPath("$.propositions[0].image.idImage").value(4000))
                .andExpect(jsonPath("$.propositions[1].libelle").value("Lyon"))
                .andExpect(jsonPath("$.propositions[1].image").doesNotExist())
                .andExpect(jsonPath("$.propositions[0].image.url").value("/api/images/4000"))
                .andExpect(jsonPath("$.image").doesNotExist());
        assertThat(compter("SELECT count(*) FROM proposition WHERE id_image = :id", 4000)).isEqualTo(1);

        // La même image ne peut pas illustrer la question elle-même, ni une autre question.
        definir(4000, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"idImage\": 4000, \"propositions\": ["
                + "{\"libelle\": \"Paris\", \"estCorrecte\": true, \"idImage\": 4000}]}")
                .andExpect(status().isUnprocessableContent());
        definir(4006, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"propositions\": ["
                + "{\"libelle\": \"Paris\", \"estCorrecte\": true, \"idImage\": 4000}]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IMAGE_DEJA_RATTACHEE"));
    }

    @Test
    void un_brouillon_est_enregistre_et_la_reponse_dit_ce_qui_manque() throws Exception {
        definir(4000, "{\"type\": \"POINTS_A_RELIER\", \"enonce\": \"\", "
                + "\"paires\": [{\"elementGauche\": \"TCP\", \"elementDroit\": \"Transport\"}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("POINTS_A_RELIER"))
                .andExpect(jsonPath("$.paires[0].elementGauche").value("TCP"))
                .andExpect(jsonPath("$.complete").value(false))
                .andExpect(jsonPath("$.manques[0]").value("Saisissez l'énoncé de la question."))
                .andExpect(jsonPath("$.manques[1]").value("Ajoutez au moins 2 paires."));

        assertThat(compter("SELECT count(*) FROM paire WHERE id_question = :id", 4000)).isEqualTo(1);
    }

    @Test
    void changer_de_type_supprime_l_ancien_contenu_et_remet_les_points_partiels_a_faux() throws Exception {
        definir(4001, "{\"type\": \"REPONSE_LIBRE\", \"enonce\": \"Protocole de transport fiable ?\", "
                + "\"motifs\": [{\"motif\": \"tcp\", \"modeMotif\": \"SIMPLE\"}, "
                + "{\"motif\": \"t[cr]p\", \"modeMotif\": \"REGEX\"}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("REPONSE_LIBRE"))
                .andExpect(jsonPath("$.propositions").isEmpty())
                .andExpect(jsonPath("$.motifs.length()").value(2))
                .andExpect(jsonPath("$.motifs[1].modeMotif").value("REGEX"))
                .andExpect(jsonPath("$.pointsPartielsDesactives").value(true))
                .andExpect(jsonPath("$.complete").value(true));

        assertThat(compter("SELECT count(*) FROM proposition WHERE id_question = :id", 4001)).isZero();
        assertThat(compter("SELECT count(*) FROM motif WHERE id_question = :id", 4001)).isEqualTo(2);
        assertThat(jdbc.sql("SELECT points_partiels || '|' || points_max FROM question WHERE id_question = 4001")
                .query(String.class).single()).isEqualTo("false|1500");
    }

    @Test
    void la_route_est_idempotente_et_ne_recree_pas_les_lignes() throws Exception {
        String premier = definir(4000, QCM_COMPLET).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        definir(4000, QCM_COMPLET).andExpect(status().isOk())
                .andExpect(jsonPath("$.propositions[0].idProposition")
                        .value((Integer) JsonPath.read(premier, "$.propositions[0].idProposition")));
    }

    @Test
    void une_image_orpheline_est_rattachee_puis_retiree() throws Exception {
        definir(4000, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"idImage\": 4000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image.idImage").value(4000))
                .andExpect(jsonPath("$.image.url").value("/api/images/4000"))
                .andExpect(jsonPath("$.image.largeur").value(4));
        assertThat(imageDe(4000)).isEqualTo(4000L);

        definir(4000, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"idImage\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image").doesNotExist());
        assertThat(imageDe(4000)).isNull();
        assertThat(jdbc.sql("SELECT count(*) FROM image WHERE id_image = 4000 AND id_question IS NULL")
                .query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void remplacer_l_image_rend_l_ancienne_orpheline() throws Exception {
        definir(4006, "{\"type\": \"QCM\", \"enonce\": \"Illustrée\", \"idImage\": 4000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image.idImage").value(4000));

        assertThat(imageDe(4006)).isEqualTo(4000L);
        assertThat(jdbc.sql("SELECT id_question FROM image WHERE id_image = 4004").query(Long.class).optional())
                .isEmpty();
    }

    @Test
    void modifier_une_question_jouee_cree_une_copie_qui_la_remplace_dans_la_derniere_version() throws Exception {
        String reponse = definir(4002, "{\"type\": \"QCM\", \"enonce\": \"Déjà jouée, corrigée\", "
                + "\"propositions\": [{\"libelle\": \"Paris\", \"estCorrecte\": true}, "
                + "{\"libelle\": \"Marseille\", \"estCorrecte\": false}], \"idImage\": 4001}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuestionRemplacee").value(4002))
                .andExpect(jsonPath("$.verrouillee").value(false))
                .andExpect(jsonPath("$.propositions[1].libelle").value("Marseille"))
                .andReturn().getResponse().getContentAsString();
        long idCopie = ((Number) JsonPath.read(reponse, "$.idQuestion")).longValue();
        long idImageCopie = ((Number) JsonPath.read(reponse, "$.image.idImage")).longValue();

        assertThat(idCopie).isNotEqualTo(4002L);
        // L'ancienne est archivée avec son contenu et son image ; la copie garde le barème, la durée, les écrans.
        assertThat(jdbc.sql("SELECT archivee FROM question WHERE id_question = 4002").query(Boolean.class).single())
                .isTrue();
        assertThat(compter("SELECT count(*) FROM proposition WHERE id_question = :id AND libelle = 'Lyon'", 4002))
                .isEqualTo(1);
        assertThat(imageDe(4002)).isEqualTo(4001L);
        assertThat(jdbc.sql("""
                        SELECT points_max || '|' || decroissance_temps || '|' || points_partiels || '|' || duree_sec
                               || '|' || verrouillee || '|' || id_quiz
                          FROM question WHERE id_question = :id
                        """).param("id", idCopie).query(String.class).single())
                .isEqualTo("800|true|true|45|false|4000");
        assertThat(compter("SELECT count(*) FROM ecran_intermediaire WHERE id_question = :id", idCopie)).isEqualTo(1);
        // Seule la dernière version présente la copie.
        assertThat(jdbc.sql("SELECT id_question FROM page_inseree WHERE id_page = 4001").query(Long.class).single())
                .isEqualTo(idCopie);
        assertThat(jdbc.sql("SELECT id_question FROM page_inseree WHERE id_page = 4000").query(Long.class).single())
                .isEqualTo(4002L);
        // La copie a sa propre image, avec son propre fichier.
        assertThat(idImageCopie).isNotEqualTo(4001L);
        String chemin = jdbc.sql("SELECT chemin_stockage FROM image WHERE id_image = :id").param("id", idImageCopie)
                .query(String.class).single();
        assertThat(chemin).startsWith("images/").endsWith(".png");
        assertThat(stockage.resolve(chemin)).exists();
    }

    @Test
    void un_element_a_relier_peut_avoir_une_image_qui_n_illustre_pas_une_autre_question() throws Exception {
        definir(4000, "{\"type\": \"POINTS_A_RELIER\", \"enonce\": \"Reliez\", \"paires\": ["
                + "{\"elementGauche\": \"\", \"elementDroit\": \"France\", \"idImageGauche\": 4000}, "
                + "{\"elementGauche\": \"Rome\", \"elementDroit\": \"Italie\"}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.paires[0].elementGauche").value(""))
                .andExpect(jsonPath("$.paires[0].imageGauche.idImage").value(4000))
                .andExpect(jsonPath("$.paires[0].imageGauche.url").value("/api/images/4000"))
                .andExpect(jsonPath("$.paires[0].imageDroite").doesNotExist())
                .andExpect(jsonPath("$.paires[1].imageGauche").doesNotExist());
        assertThat(compter("SELECT count(*) FROM paire WHERE id_image_gauche = :id", 4000)).isEqualTo(1);

        // Renvoyer le même contenu ne change rien ; l'image ne peut pas servir à une autre question.
        definir(4000, "{\"type\": \"POINTS_A_RELIER\", \"enonce\": \"Reliez\", \"paires\": ["
                + "{\"elementGauche\": \"\", \"elementDroit\": \"France\", \"idImageGauche\": 4000}, "
                + "{\"elementGauche\": \"Rome\", \"elementDroit\": \"Italie\"}]}")
                .andExpect(status().isOk());
        definir(4006, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"propositions\": ["
                + "{\"libelle\": \"Paris\", \"estCorrecte\": true, \"idImage\": 4000}]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IMAGE_DEJA_RATTACHEE"));
        definir(4000, "{\"type\": \"POINTS_A_RELIER\", \"enonce\": \"Reliez\", \"idImage\": 4000, \"paires\": ["
                + "{\"elementGauche\": \"\", \"elementDroit\": \"France\", \"idImageGauche\": 4000}]}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void la_copie_d_une_question_jouee_copie_aussi_une_image_deplacee_d_une_proposition_vers_la_question()
            throws Exception {
        jdbc.sql("UPDATE proposition SET id_image = 4000 WHERE id_proposition = 4000").update();

        String reponse = definir(4002, "{\"type\": \"QCM\", \"enonce\": \"Déjà jouée\", \"idImage\": 4000, "
                + "\"propositions\": [{\"libelle\": \"Paris\", \"estCorrecte\": true}, "
                + "{\"libelle\": \"Lyon\", \"estCorrecte\": false}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuestionRemplacee").value(4002))
                .andExpect(jsonPath("$.propositions[0].image").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long idImageCopie = ((Number) JsonPath.read(reponse, "$.image.idImage")).longValue();

        // L'ancienne garde son image de proposition ; la copie a la sienne, avec son propre fichier.
        assertThat(idImageCopie).isNotEqualTo(4000L);
        assertThat(compter("SELECT count(*) FROM proposition WHERE id_image = :id AND id_question = 4002", 4000))
                .isEqualTo(1);
        String chemin = jdbc.sql("SELECT chemin_stockage FROM image WHERE id_image = :id").param("id", idImageCopie)
                .query(String.class).single();
        assertThat(stockage.resolve(chemin)).exists();
    }

    @Test
    void renvoyer_le_contenu_d_une_question_jouee_ne_la_duplique_pas() throws Exception {
        definir(4002, "{\"type\": \"QCM\", \"enonce\": \"Déjà jouée\", \"propositions\": ["
                + "{\"libelle\": \"Paris\", \"estCorrecte\": true}, {\"libelle\": \"Lyon\", \"estCorrecte\": false}], "
                + "\"idImage\": 4001}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idQuestion").value(4002))
                .andExpect(jsonPath("$.idQuestionRemplacee").doesNotExist())
                .andExpect(jsonPath("$.verrouillee").value(true));

        assertThat(jdbc.sql("SELECT count(*) FROM question WHERE id_quiz = 4000").query(Long.class).single())
                .isEqualTo(5);
    }

    @Test
    void une_question_inexistante_archivee_ou_d_un_autre_enseignant_repond_404() throws Exception {
        for (long idQuestion : new long[] {9999, 4004, 4005}) {
            definir(idQuestion, QCM_COMPLET)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("QUESTION_INTROUVABLE"));
            mvc.perform(get("/api/questions/" + idQuestion + "/contenu"))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void un_quiz_en_seance_refuse_la_modification() throws Exception {
        definir(4003, QCM_COMPLET)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUIZ_EN_SEANCE"));
        assertThat(compter("SELECT count(*) FROM proposition WHERE id_question = :id", 4003)).isZero();
    }

    @Test
    void un_contenu_invalide_est_refuse_sur_le_champ_fautif_sans_rien_ecrire() throws Exception {
        definir(4001, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"propositions\": ["
                + "{\"libelle\": \"A\", \"estCorrecte\": true}, {\"libelle\": \"a\", \"estCorrecte\": false}]}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CONTENU_INVALIDE"))
                .andExpect(jsonPath("$.champs['propositions[1].libelle']")
                        .value("Cette proposition est déjà dans la liste."));
        definir(4001, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"motifs\": [{\"motif\": \"a\", \"modeMotif\": \"SIMPLE\"}]}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.champs.motifs").exists());

        assertThat(compter("SELECT count(*) FROM proposition WHERE id_question = :id", 4001)).isEqualTo(2);
    }

    @Test
    void une_expression_reguliere_invalide_est_refusee() throws Exception {
        definir(4000, "{\"type\": \"REPONSE_LIBRE\", \"enonce\": \"Q\", "
                + "\"motifs\": [{\"motif\": \"(tcp\", \"modeMotif\": \"REGEX\"}]}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("MOTIF_INVALIDE"))
                .andExpect(jsonPath("$.champs['motifs[0].motif']")
                        .value("Ce motif n'est pas une expression régulière valide."));
    }

    @Test
    void un_corps_mal_forme_repond_400() throws Exception {
        definir(4000, "{\"enonce\": \"Q\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
                .andExpect(jsonPath("$.champs.type").exists());
        definir(4000, "{\"type\": \"VRAI_FAUX\"}").andExpect(status().isBadRequest());
        definir(4000, "{\"type\": \"QCM\", \"propositions\": [null]}").andExpect(status().isBadRequest());
    }

    @Test
    void une_image_introuvable_ou_deja_rattachee_est_refusee() throws Exception {
        for (long idImage : new long[] {9999, 4002, 4003}) {
            definir(4000, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"idImage\": " + idImage + "}")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IMAGE_INTROUVABLE"));
        }
        definir(4000, "{\"type\": \"QCM\", \"enonce\": \"Q\", \"idImage\": 4004}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IMAGE_DEJA_RATTACHEE"));
        assertThat(imageDe(4000)).isNull();
    }

    @Test
    void le_contenu_actuel_est_lu_pour_remplir_l_editeur() throws Exception {
        mvc.perform(get("/api/questions/4002/contenu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("QCM"))
                .andExpect(jsonPath("$.verrouillee").value(true))
                .andExpect(jsonPath("$.propositions.length()").value(2))
                .andExpect(jsonPath("$.image.idImage").value(4001))
                .andExpect(jsonPath("$.complete").value(true));
        mvc.perform(get("/api/questions/4000/contenu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(false));
    }

    @Test
    void un_motif_est_teste_sur_un_exemple_normalise() throws Exception {
        mvc.perform(post("/api/motifs/test").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motif\": \"tcp\", \"modeMotif\": \"SIMPLE\", \"exemple\": \"  TCP \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correspond").value(true));
        mvc.perform(post("/api/motifs/test").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motif\": \"t[cr]p\", \"modeMotif\": \"REGEX\", \"exemple\": \"udp\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correspond").value(false));
        mvc.perform(post("/api/motifs/test").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motif\": \"(tcp\", \"modeMotif\": \"REGEX\", \"exemple\": \"tcp\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("MOTIF_INVALIDE"))
                .andExpect(jsonPath("$.champs.motif").exists());
    }

    @Test
    void un_visiteur_est_refuse() throws Exception {
        mvc.perform(put("/api/questions/4000/contenu").with(anonymous()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(QCM_COMPLET))
                .andExpect(status().isUnauthorized());
    }
}

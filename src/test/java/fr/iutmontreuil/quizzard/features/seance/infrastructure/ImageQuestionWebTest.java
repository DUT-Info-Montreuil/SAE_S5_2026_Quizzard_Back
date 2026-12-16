package fr.iutmontreuil.quizzard.features.seance.infrastructure;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;

/**
 * Tickets 145 et 146 de bout en bout sur PostgreSQL (sécurité fermée) : les images de la question ouverte et de ses
 * propositions sont annoncées avec leurs dimensions dans l'état de l'étudiant, puis servies par les routes publiques,
 * sans jeton, pour la question ouverte seulement.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/seance/seance-en-cours.sql")
class ImageQuestionWebTest {

    private static final String SEANCE = "/api/public/sessions/QUIZ-UC9";
    private static final byte[] OCTETS_QUESTION = {1, 2, 3};
    private static final byte[] OCTETS_PROPOSITION = {4, 5, 6};

    @TempDir
    static Path stockage;

    @DynamicPropertySource
    static void dossierDeStockage(DynamicPropertyRegistry proprietes) {
        proprietes.add("quizzard.stockage.dossier", stockage::toString);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    Clock horloge;

    /**
     * Question 1000 (ouverte) : une image, et une image sur sa proposition 1001 (SMTP). Question 1001 (à venir) : une
     * image, qui ne doit pas sortir avant son ouverture.
     */
    @BeforeEach
    void imagesEtQuestionOuverte() throws IOException {
        Files.createDirectories(stockage.resolve("images"));
        Files.write(stockage.resolve("images/question.png"), OCTETS_QUESTION);
        Files.write(stockage.resolve("images/proposition.webp"), OCTETS_PROPOSITION);
        Files.write(stockage.resolve("images/a-venir.png"), new byte[] {7});
        jdbc.sql("""
                INSERT INTO image (id_image, nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur,
                                   empreinte, date_ajout, id_enseignant, id_question)
                VALUES (1000, 'question.png', 'images/question.png', 'image/png', 3, 1200, 800, repeat('a', 64),
                        LOCALTIMESTAMP, 1000, 1000),
                       (1001, 'proposition.webp', 'images/proposition.webp', 'image/webp', 3, 600, 400,
                        repeat('b', 64), LOCALTIMESTAMP, 1000, NULL),
                       (1002, 'a-venir.png', 'images/a-venir.png', 'image/png', 1, 10, 10, repeat('c', 64),
                        LOCALTIMESTAMP, 1000, 1001)
                """).update();
        jdbc.sql("UPDATE proposition SET id_image = 1001 WHERE id_proposition = 1001").update();
        jdbc.sql("UPDATE session_quiz SET position_courante = 1, echeance_question = :e WHERE id_session = 1000")
                .param("e", LocalDateTime.now(horloge).plusSeconds(15)).update();
    }

    private ResultActions lire(String chemin) throws Exception {
        return mvc.perform(get(SEANCE + chemin));
    }

    @Test
    void l_etat_annonce_les_dimensions_des_images_sans_chemin_ni_identifiant() throws Exception {
        mvc.perform(get(SEANCE + "/etat").header("X-Jeton-Participant", "jeton-de-test-uc9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question.image.largeur").value(1200))
                .andExpect(jsonPath("$.question.image.hauteur").value(800))
                .andExpect(jsonPath("$.question.image.idImage").doesNotExist())
                .andExpect(jsonPath("$.question.propositions[0].image").doesNotExist())
                .andExpect(jsonPath("$.question.propositions[0].length()").value(2))
                .andExpect(jsonPath("$.question.propositions[1].image.largeur").value(600))
                .andExpect(jsonPath("$.question.propositions[1].image.hauteur").value(400));
    }

    @Test
    void l_image_de_la_question_ouverte_est_servie_sans_jeton() throws Exception {
        lire("/questions/1000/image")
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "max-age=600, private"))
                .andExpect(content().bytes(OCTETS_QUESTION));
    }

    @Test
    void l_image_d_une_proposition_de_la_question_ouverte_est_servie() throws Exception {
        lire("/questions/1000/propositions/1001/image")
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/webp"))
                .andExpect(content().bytes(OCTETS_PROPOSITION));
    }

    @Test
    void une_image_absente_d_une_question_a_venir_ou_d_une_autre_question_donne_404() throws Exception {
        for (String chemin : new String[] {
                "/questions/1001/image",                    // question à venir
                "/questions/1000/propositions/1000/image",  // proposition sans image
                "/questions/1000/propositions/1002/image",  // autre proposition sans image
                "/questions/1001/propositions/1001/image",  // proposition d'une autre question
                "/questions/9999/image"}) {
            lire(chemin)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IMAGE_INTROUVABLE"));
        }
    }

    @Test
    void rien_n_est_servi_quand_la_seance_est_close_ou_le_code_inconnu() throws Exception {
        jdbc.sql("UPDATE session_quiz SET etat = 'CLOTUREE' WHERE id_session = 1000").update();
        lire("/questions/1000/image").andExpect(status().isNotFound());

        mvc.perform(get("/api/public/sessions/INCONNU/questions/1000/image")).andExpect(status().isNotFound());
    }

    @Test
    void les_images_des_elements_a_relier_sont_annoncees_et_servies_de_leur_cote() throws Exception {
        Files.write(stockage.resolve("images/gauche.png"), OCTETS_QUESTION);
        Files.write(stockage.resolve("images/droite.png"), OCTETS_PROPOSITION);
        jdbc.sql("""
                INSERT INTO image (id_image, nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur,
                                   empreinte, date_ajout, id_enseignant)
                VALUES (1003, 'gauche.png', 'images/gauche.png', 'image/png', 3, 300, 200, repeat('d', 64),
                        LOCALTIMESTAMP, 1000),
                       (1004, 'droite.png', 'images/droite.png', 'image/png', 3, 400, 300, repeat('e', 64),
                        LOCALTIMESTAMP, 1000)
                """).update();
        jdbc.sql("UPDATE paire SET id_image_gauche = 1003 WHERE id_paire = 1000").update();
        jdbc.sql("UPDATE paire SET id_image_droite = 1004 WHERE id_paire = 1001").update();
        // Question « points à relier » (1001) ouverte, colonnes mélangées avec une graine connue du test.
        jdbc.sql("UPDATE session_quiz SET position_courante = 2 WHERE id_session = 1000").update();
        jdbc.sql("UPDATE seance_question SET graine_melange = 7 WHERE id_session = 1000 AND id_question = 1001")
                .update();
        ElementsARelier elements = ElementsARelier.melanger(List.of(1000L, 1001L, 1002L), 7);
        long gauche = elements.idGauche(1000L);
        long droite = elements.idDroite(1001L);

        mvc.perform(get(SEANCE + "/etat").header("X-Jeton-Participant", "jeton-de-test-uc9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question.elementsGauche[*].id", containsInAnyOrder(1, 2, 3)))
                .andExpect(jsonPath("$.question.elementsGauche[?(@.id == " + gauche + ")].image.largeur").value(300))
                .andExpect(jsonPath("$.question.elementsGauche[?(@.id == " + elements.idGauche(1001L) + ")].image")
                        .isEmpty())
                .andExpect(jsonPath("$.question.elementsDroite[?(@.id == " + droite + ")].image.hauteur").value(300))
                .andExpect(jsonPath("$.question.elementsDroite[?(@.id == " + elements.idDroite(1000L) + ")].image")
                        .isEmpty());

        lire("/questions/1001/elements-gauche/" + gauche + "/image")
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(content().bytes(OCTETS_QUESTION));
        lire("/questions/1001/elements-droite/" + droite + "/image")
                .andExpect(status().isOk())
                .andExpect(content().bytes(OCTETS_PROPOSITION));
        // Élément sans image, élément inconnu, ancienne adresse par paire ou question pas ouverte : même 404.
        for (String chemin : new String[] {"/questions/1001/elements-droite/" + elements.idDroite(1000L) + "/image",
                "/questions/1001/elements-gauche/9/image", "/questions/1001/elements-gauche/1000/image",
                "/questions/1000/elements-gauche/1/image"}) {
            lire(chemin)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IMAGE_INTROUVABLE"));
        }
    }

    @Test
    void une_image_dont_le_fichier_a_disparu_donne_404() throws Exception {
        Files.delete(stockage.resolve("images/question.png"));

        lire("/questions/1000/image")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("IMAGE_INTROUVABLE"));
    }
}

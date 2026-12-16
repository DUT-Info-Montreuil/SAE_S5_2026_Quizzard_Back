package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * Téléversement et lecture d'une image de question (UC4) de bout en bout : type réel, taille, réduction à 1 920 px,
 * rangement hors de l'espace public, action sensible et tableau des cas d'erreur du téléversement.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/quiz/questions-a-editer.sql")
@WithMockUser(username = "enseignant.test", roles = "ENSEIGNANT")
class TeleverserImageWebTest {

    /** WebP sans perte de 1 × 1 pixel. */
    private static final String WEBP_1X1 = "UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==";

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

    private static byte[] image(String format, int largeur, int hauteur) throws IOException {
        BufferedImage image = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xFF0000);
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, sortie)).isTrue();
        return sortie.toByteArray();
    }

    private ResultActions televerser(String nom, byte[] octets) throws Exception {
        return mvc.perform(multipart("/api/images").file(new MockMultipartFile("fichier", nom,
                "application/octet-stream", octets)).with(csrf()));
    }

    private long nombreImages() {
        return jdbc.sql("SELECT count(*) FROM image").query(Long.class).single();
    }

    @Test
    void une_image_png_est_rangee_sans_question_et_tracee() throws Exception {
        byte[] png = image("png", 40, 30);
        String reponse = televerser("schema.png", png)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.typeMime").value("image/png"))
                .andExpect(jsonPath("$.largeur").value(40))
                .andExpect(jsonPath("$.hauteur").value(30))
                .andExpect(jsonPath("$.tailleOctets").value(png.length))
                .andReturn().getResponse().getContentAsString();
        long idImage = ((Number) JsonPath.read(reponse, "$.idImage")).longValue();
        assertThat((String) JsonPath.read(reponse, "$.url")).isEqualTo("/api/images/" + idImage);

        String chemin = jdbc.sql("SELECT chemin_stockage FROM image WHERE id_image = :id AND id_question IS NULL")
                .param("id", idImage).query(String.class).single();
        assertThat(chemin).startsWith("images/").endsWith(".png").doesNotContain("schema");
        assertThat(Files.readAllBytes(stockage.resolve(chemin))).isEqualTo(png);
        assertThat(jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = 'image_televersee' "
                + "AND cible = :cible").param("cible", String.valueOf(idImage)).query(Long.class).single())
                .isEqualTo(1);

        mvc.perform(get("/api/images/" + idImage))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "private"))
                .andExpect(content().bytes(png));
    }

    @Test
    void une_image_large_est_reduite_a_1920_px_en_gardant_ses_proportions() throws Exception {
        televerser("large.jpg", image("jpeg", 3840, 200))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.typeMime").value("image/jpeg"))
                .andExpect(jsonPath("$.largeur").value(1920))
                .andExpect(jsonPath("$.hauteur").value(100));
    }

    @Test
    void le_type_reel_est_lu_dans_le_fichier_et_le_webp_est_accepte() throws Exception {
        televerser("photo.jpg", image("png", 10, 10))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.typeMime").value("image/png"));
        televerser("icone.webp", Base64.getDecoder().decode(WEBP_1X1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.typeMime").value("image/webp"))
                .andExpect(jsonPath("$.largeur").value(1));
    }

    @Test
    void un_gif_un_svg_ou_un_texte_est_refuse_en_415() throws Exception {
        long avant = nombreImages();
        televerser("anim.gif", image("gif", 10, 10))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("IMAGE_TYPE_INVALIDE"))
                .andExpect(jsonPath("$.error").value("Formats acceptés : PNG, JPEG ou WebP."));
        televerser("dessin.png", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes())
                .andExpect(status().isUnsupportedMediaType());
        assertThat(nombreImages()).isEqualTo(avant);
    }

    @Test
    void une_image_de_plus_de_2_mo_est_refusee_en_413() throws Exception {
        byte[] grosse = Arrays.copyOf(image("png", 10, 10), 2 * 1024 * 1024 + 1);
        televerser("grosse.png", grosse)
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.code").value("IMAGE_TROP_VOLUMINEUSE"))
                .andExpect(jsonPath("$.error").value("L'image dépasse 2 Mo."));
    }

    @Test
    void une_image_corrompue_ou_vide_est_refusee_en_422() throws Exception {
        byte[] png = image("png", 10, 10);
        byte[] corrompue = Arrays.copyOf(png, 20);
        televerser("corrompue.png", corrompue)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IMAGE_ILLISIBLE"))
                .andExpect(jsonPath("$.champs.fichier").value("L'image est illisible."));
        televerser("vide.png", new byte[0])
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IMAGE_ILLISIBLE"));
    }

    @Test
    void l_image_d_un_autre_enseignant_ou_sans_fichier_repond_404() throws Exception {
        for (long idImage : new long[] {4002, 4003, 9999}) {
            mvc.perform(get("/api/images/" + idImage))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IMAGE_INTROUVABLE"));
        }
    }
}

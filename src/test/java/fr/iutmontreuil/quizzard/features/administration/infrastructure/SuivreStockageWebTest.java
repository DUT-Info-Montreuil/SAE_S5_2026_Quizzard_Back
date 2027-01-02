package fr.iutmontreuil.quizzard.features.administration.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import org.springframework.util.FileSystemUtils;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC19 de bout en bout : les quatre routes de E12 sur une base et un dossier de stockage réels, les accès refusés et
 * l'absence de toute donnée d'étudiant.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Sql("/administration/stockage.sql")
class SuivreStockageWebTest {

    private static final String STOCKAGE = "/api/admin/stockage";
    private static final String CONTENUS = "/api/admin/contenus";
    private static final String ORPHELINS = "/api/admin/fichiers/orphelins";
    private static final String JOURNAL = "/api/admin/journal";

    @TempDir
    static Path base;

    @DynamicPropertySource
    static void dossierDeStockage(DynamicPropertyRegistry proprietes) {
        proprietes.add("quizzard.stockage.dossier", () -> base.resolve("stockage").toString());
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    Path dossier;

    @BeforeEach
    void remplirLeDisque() throws Exception {
        dossier = base.resolve("stockage");
        FileSystemUtils.deleteRecursively(dossier);
        Instant ancien = Instant.now().minus(Duration.ofDays(2));
        ecrire("cours/v2.pdf", 1000, ancien);
        ecrire("images/libre.png", 70, ancien);
        ecrire("temporaire/import-1.pdf", 300, ancien);
        ecrire("cours/inconnu.pdf", 30, ancien);
        ecrire("temporaire/import-2.pdf", 600, Instant.now());
    }

    private void ecrire(String chemin, int taille, Instant date) throws Exception {
        Path fichier = dossier.resolve(chemin);
        Files.createDirectories(fichier.getParent());
        Files.write(fichier, new byte[taille]);
        Files.setLastModifiedTime(fichier, FileTime.from(date));
    }

    private ResultActions lire(String route) throws Exception {
        return mvc.perform(get(route).with(user("admin.test").roles("ADMINISTRATEUR")));
    }

    private static String corps(ResultActions reponse) throws Exception {
        return reponse.andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private long consultations() {
        return jdbc.sql("SELECT count(*) FROM journal_evenement WHERE type_action = 'stockage_consulte'")
                .query(Long.class).single();
    }

    @Test
    void l_occupation_donne_le_disque_l_historique_les_orphelins_et_le_seuil_par_defaut() throws Exception {
        String reponse = corps(lire(STOCKAGE)
                .andExpect(jsonPath("$.orphelinsOctets").value(400))
                .andExpect(jsonPath("$.seuilAlertePourcent").value(80))
                .andExpect(jsonPath("$.alerte").isBoolean()));

        long total = ((Number) JsonPath.read(reponse, "$.totalOctets")).longValue();
        long utilise = ((Number) JsonPath.read(reponse, "$.utiliseOctets")).longValue();
        assertThat(total).isPositive();
        assertThat(utilise).isBetween(1L, total);
        assertThat(((Number) JsonPath.read(reponse, "$.historiqueSeancesOctets")).longValue()).isPositive();
    }

    @Test
    void seule_l_occupation_journalise_la_consultation() throws Exception {
        corps(lire(CONTENUS));
        corps(lire(ORPHELINS));
        corps(lire(JOURNAL));
        assertThat(consultations()).isZero();

        corps(lire(STOCKAGE));

        assertThat(consultations()).isEqualTo(1);
        lire(JOURNAL)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].action").value("CONSULTATION"))
                .andExpect(jsonPath("$[0].date").isNotEmpty())
                .andExpect(jsonPath("$[0].nom").isEmpty())
                .andExpect(jsonPath("$[0].espaceLibere").isEmpty())
                .andExpect(jsonPath("$[0].nombreSeances").isEmpty());
    }

    @Test
    void les_contenus_sont_mesures_et_tries_du_plus_volumineux_au_plus_leger() throws Exception {
        String reponse = corps(lire(CONTENUS));

        assertThat(JsonPath.<List<String>>read(reponse, "$[*].titre"))
                .containsExactly("CM 2 Réseaux", "Quiz révision S3", "Algorithmique", "Quiz vide");
        // PDF de la version 2 (1000) et images du quiz (100 + 20 + 3 + 4) ; les fichiers supprimés ne comptent pas.
        assertThat(JsonPath.<Map<String, Object>>read(reponse, "$[0]"))
                .containsEntry("type", "COURS").containsEntry("id", 5100).containsEntry("numeroVersion", 2)
                .containsEntry("enseignant", "J. Martin").containsEntry("taille", 1127)
                .containsEntry("nombreSeances", 2).containsEntry("archive", false).hasSize(9);
        assertThat(JsonPath.<Map<String, Object>>read(reponse, "$[1]"))
                .containsEntry("type", "QUIZ").containsEntry("id", 5100).containsEntry("numeroVersion", null)
                .containsEntry("taille", 127).containsEntry("nombreSeances", 2);
        assertThat(OffsetDateTime.parse(JsonPath.read(reponse, "$[1].dateDerniereSeance")).toInstant())
                .isEqualTo(LocalDateTime.of(2026, 9, 12, 10, 15).atZone(ZoneId.systemDefault()).toInstant());
    }

    @Test
    void un_contenu_sans_seance_ni_image_reste_liste() throws Exception {
        String reponse = corps(lire(CONTENUS));

        assertThat(JsonPath.<Map<String, Object>>read(reponse, "$[2]"))
                .containsEntry("taille", 40).containsEntry("nombreSeances", 0)
                .containsEntry("dateDerniereSeance", null).containsEntry("archive", true)
                .containsEntry("enseignant", "Durand");
        assertThat(JsonPath.<Map<String, Object>>read(reponse, "$[3]"))
                .containsEntry("type", "QUIZ").containsEntry("taille", 0).containsEntry("archive", true);
    }

    @Test
    void les_orphelins_sont_les_fichiers_et_les_images_anciens_que_rien_n_utilise() throws Exception {
        String reponse = corps(lire(ORPHELINS));

        assertThat(JsonPath.<List<String>>read(reponse, "$[*].nom"))
                .containsExactly("import-1.pdf", "libre.png", "inconnu.pdf");
        assertThat(JsonPath.<List<Integer>>read(reponse, "$[*].taille")).containsExactly(300, 70, 30);
        assertThat(JsonPath.<String>read(reponse, "$[1].idFichier")).isEqualTo("i-5105");
        assertThat(JsonPath.<String>read(reponse, "$[0].date")).isNotEmpty();
    }

    @Test
    void le_journal_relit_le_titre_et_nomme_par_son_numero_un_contenu_supprime() throws Exception {
        // Actions de l'UC20, écrites comme le prévoit son dossier ; « quiz_lance » n'est pas une action d'administration.
        jdbc.sql("""
                INSERT INTO journal_evenement (date_heure, type_action, cible, details) VALUES
                (TIMESTAMP '2026-10-01 10:00', 'contenu_archive', '5100',
                 '{"cible":5100,"type":"QUIZ","nombreSeances":2}'),
                (TIMESTAMP '2026-10-01 10:01', 'fichiers_supprimes', '5100',
                 '{"cible":5100,"type":"QUIZ","espaceLibere":220200960}'),
                (TIMESTAMP '2026-10-01 10:02', 'contenu_supprime', '12', '{"cible":12,"type":"COURS"}'),
                (TIMESTAMP '2026-10-01 10:03', 'orphelin_supprime', 'import-9.pdf',
                 '{"cible":"import-9.pdf","espaceLibere":7}'),
                (TIMESTAMP '2026-10-01 10:04', 'quiz_lance', '5100', 'pas du JSON')
                """).update();

        String reponse = corps(lire(JOURNAL));

        assertThat(JsonPath.<List<String>>read(reponse, "$[*].action"))
                .containsExactly("SUPPRESSION", "SUPPRESSION", "SUPPRESSION_FICHIERS", "ARCHIVAGE");
        assertThat(JsonPath.<List<String>>read(reponse, "$[*].nom"))
                .containsExactly("import-9.pdf", "Cours n° 12", "Quiz révision S3", "Quiz révision S3");
        assertThat(JsonPath.<List<Integer>>read(reponse, "$[*].espaceLibere"))
                .containsExactly(7, null, 220200960, null);
        assertThat(JsonPath.<List<Integer>>read(reponse, "$[*].nombreSeances"))
                .containsExactly(null, null, null, 2);
    }

    @Test
    void le_journal_s_arrete_aux_50_dernieres_actions() throws Exception {
        jdbc.sql("""
                INSERT INTO journal_evenement (date_heure, type_action, cible, details)
                SELECT TIMESTAMP '2026-10-01 10:00' + n * INTERVAL '1 minute', 'contenu_supprime', n::TEXT,
                       '{"type":"QUIZ"}'
                  FROM generate_series(1, 60) AS n
                """).update();

        lire(JOURNAL)
                .andExpect(jsonPath("$.length()").value(50))
                .andExpect(jsonPath("$[0].nom").value("Quiz n° 60"))
                .andExpect(jsonPath("$[49].nom").value("Quiz n° 11"));
    }

    @Test
    void un_dossier_illisible_repond_500_sans_bloquer_les_autres_blocs() throws Exception {
        FileSystemUtils.deleteRecursively(dossier);
        Files.createFile(dossier);
        try {
            for (String route : List.of(STOCKAGE, ORPHELINS)) {
                lire(route)
                        .andExpect(status().isInternalServerError())
                        .andExpect(jsonPath("$.code").value("ERREUR_SERVEUR"))
                        .andExpect(jsonPath("$.error").value("Une erreur est survenue. Réessayez dans un instant."));
            }
            assertThat(consultations()).isZero();
            lire(CONTENUS).andExpect(status().isOk());
            lire(JOURNAL).andExpect(status().isOk());
        } finally {
            Files.delete(dossier);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {STOCKAGE, CONTENUS, ORPHELINS, JOURNAL})
    void chaque_route_est_reservee_a_l_administrateur(String route) throws Exception {
        mvc.perform(get(route))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Vous devez être connecté."));
        mvc.perform(get(route).with(user("ldap.martin").roles("ENSEIGNANT")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Action non autorisée."));
    }

    @ParameterizedTest
    @ValueSource(strings = {STOCKAGE, CONTENUS, ORPHELINS, JOURNAL})
    void aucune_donnee_d_etudiant_ni_nom_de_fichier_d_origine_ne_sort(String route) throws Exception {
        assertThat(corps(lire(route))).doesNotContain("PseudoEtudiant", "ldap.", "NomEtudiant", "PrenomEtudiant",
                "87654", "nom-donne-par-l-enseignant");
    }
}

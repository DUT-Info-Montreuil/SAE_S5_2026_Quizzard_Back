package fr.iutmontreuil.quizzard.features.cours.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.cours.FixturesImport;
import fr.iutmontreuil.quizzard.features.cours.FixturesImport.Enseignant;
import fr.iutmontreuil.quizzard.features.cours.PdfDeTest;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC6 de bout en bout (contrôleur, cas d'usage, PDFBox, disque, PostgreSQL) : nouvelle version, pages proposées,
 * validation, blocage du lancement, tableau des cas d'erreur, tout ou rien et sécurité.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class NouvelleVersionWebTest {

    private static final String ADRESSAGE = "Adressage IP masque sous-réseau passerelle diffusion";
    private static final String ROUTAGE = "Routage dynamique OSPF table métrique voisins";
    private static final String TRANSPORT = "Transport TCP UDP ports segments connexion";
    private static final String SECURITE = "Sécurité TLS certificat chiffrement signature clés";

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
    @MockitoSpyBean
    JournalEvenements journal;

    FixturesImport fixtures;
    Enseignant enseignant;
    byte[] pdfV1;
    int idCours;
    int idV1;

    @BeforeEach
    void importerLaPremiereVersion() throws Exception {
        for (Path fichier : fichiersStockes()) {
            Files.delete(fichier);
        }
        fixtures = new FixturesImport(jdbc);
        enseignant = fixtures.creerEnseignant();
        pdfV1 = PdfDeTest.avecTextes(ADRESSAGE + " 1", ROUTAGE + " 2", TRANSPORT + " 3");
        idCours = lire(envoyer(multipart("/api/cours").file(fichier(pdfV1)).param("titre", "Réseaux"))
                .andExpect(status().isCreated()), "$.idCours");
        idV1 = derniereVersion();
    }

    @AfterEach
    void nettoyer() {
        fixtures.nettoyer();
    }

    @Test
    void importer_cree_la_version_2_et_propose_la_position_de_chaque_page(CapturedOutput logs) throws Exception {
        int quizAvant = insererQuiz(0);
        int quizRoutage = insererQuiz(2);
        int classement = insererClassement(2, 1);
        int quizTransport = insererQuiz(3);
        byte[] pdf = PdfDeTest.avecTextes(ADRESSAGE + " 1", SECURITE + " 2", ROUTAGE + " 3");

        ResultActions reponse = importer("Dupont-v2.pdf", pdf).andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/cours/" + idCours))
                .andExpect(jsonPath("$.idCours").value(idCours))
                .andExpect(jsonPath("$.numeroVersion").value(2))
                .andExpect(jsonPath("$.nbPages").value(3))
                .andExpect(jsonPath("$.pages[*].type", contains("QUIZ", "QUIZ", "CLASSEMENT", "QUIZ")))
                .andExpect(jsonPath("$.pages[*].numeroPage", contains(0, 3, 3, 3)))
                .andExpect(jsonPath("$.pages[*].ordre", contains(0, 0, 1, 2)))
                .andExpect(jsonPath("$.pages[*].numeroPagePrecedent", contains(0, 2, 2, 3)))
                .andExpect(jsonPath("$.pages[*].etatProposition",
                        contains("INCHANGEE", "DEPLACEE", "DEPLACEE", "A_VERIFIER")))
                .andExpect(jsonPath("$.pages[*].valide", everyItem(is(false))))
                .andExpect(jsonPath("$.pages[2].nomClassement").value("Semestre 5"));

        // Mêmes questions et même classement, rien n'est copié ; la version 1 garde ses pages et son fichier.
        int idV2 = lire(reponse, "$.idVersion");
        assertThat(idV2).isEqualTo(derniereVersion());
        assertThat(contenus(idV2)).containsExactly(quizAvant, quizRoutage, classement, quizTransport);
        assertThat(contenus(idV1)).containsExactlyElementsOf(contenus(idV2));
        assertThat(fichiersStockes()).hasSize(2);
        assertThat(jdbc.sql("SELECT repere_texte FROM page_inseree WHERE id_version = :id AND ordre = 2")
                .param("id", idV2).query(String.class).single()).isEqualTo(ROUTAGE + " 3");

        // L'aperçu se rouvre après un rechargement ; le titre du cours ne change pas.
        pages(idV2).andExpect(jsonPath("$[1].etatProposition").value("DEPLACEE"))
                .andExpect(jsonPath("$[1].numeroPagePrecedent").value(2));
        envoyer(get("/api/cours/" + idCours)).andExpect(jsonPath("$.titre").value("Réseaux"))
                .andExpect(jsonPath("$.numeroVersion").value(2));

        assertThat(jdbc.sql("SELECT details::text FROM journal_evenement WHERE type_action = 'version_importee' "
                + "AND cible = :cible").param("cible", String.valueOf(idCours)).query(String.class).single())
                .contains("nbPagesReprises", "nbAVerifier").doesNotContain("Dupont");
        assertThat(logs.getOut()).contains("version_importee").doesNotContain("Dupont").doesNotContain("OSPF");
    }

    @Test
    void un_cours_sans_page_inseree_est_utilisable_aussitot() throws Exception {
        importer("v2.pdf", PdfDeTest.pages(5)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nbPages").value(5))
                .andExpect(jsonPath("$.pages").isEmpty());
    }

    @Test
    void les_questions_et_les_quiz_archives_ne_sont_pas_repris() throws Exception {
        int gardee = insererQuiz(1);
        int questionArchivee = insererQuiz(1);
        int quizArchive = insererQuiz(2);
        jdbc.sql("UPDATE question SET archivee = TRUE WHERE id_question = :id").param("id", questionArchivee).update();
        jdbc.sql("UPDATE quiz SET archive = TRUE WHERE id_quiz = (SELECT id_quiz FROM question WHERE id_question = :id)")
                .param("id", quizArchive).update();

        importer("v2.pdf", PdfDeTest.avecTextes(ADRESSAGE)).andExpect(status().isCreated());

        assertThat(contenus(derniereVersion())).containsExactly(gardee);
    }

    @Test
    void l_ancien_pdf_absent_laisse_le_repere_enregistre_ou_une_page_a_verifier() throws Exception {
        insererQuiz(1);
        jdbc.sql("UPDATE page_inseree SET repere_texte = :repere WHERE id_version = :id")
                .param("repere", ADRESSAGE).param("id", idV1).update();
        insererQuiz(2);
        for (Path fichier : fichiersStockes()) {
            Files.delete(fichier);
        }

        importer("v2.pdf", PdfDeTest.avecTextes("Plan", ADRESSAGE, ROUTAGE)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.pages[*].etatProposition", contains("DEPLACEE", "A_VERIFIER")))
                .andExpect(jsonPath("$.pages[*].numeroPage", contains(2, 2)));
    }

    @Test
    void valider_confirme_toutes_les_positions_et_un_second_appel_repond_pareil() throws Exception {
        insererQuiz(1);
        insererQuiz(3);
        importer("v2.pdf", PdfDeTest.avecTextes(ADRESSAGE)).andExpect(status().isCreated());
        int idV2 = derniereVersion();

        for (int appel = 0; appel < 2; appel++) {
            valider(idV2).andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[*].valide", everyItem(is(true))))
                    .andExpect(jsonPath("$[*].etatProposition", everyItem(nullValue())))
                    .andExpect(jsonPath("$[*].numeroPagePrecedent", everyItem(nullValue())));
        }
        valider(idV1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_PERIMEE"));
    }

    @Test
    void deplacer_une_page_pendant_l_apercu_valide_cette_page_seulement() throws Exception {
        insererQuiz(1);
        insererQuiz(3);
        importer("v2.pdf", PdfDeTest.avecTextes(ADRESSAGE, SECURITE, ROUTAGE)).andExpect(status().isCreated());
        int idPage = lire(pages(derniereVersion()), "$[1].idPage");

        envoyer(patch("/api/pages/" + idPage).contentType(MediaType.APPLICATION_JSON)
                .content("{\"numeroPage\": 2, \"ordre\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].valide", contains(false, true)))
                .andExpect(jsonPath("$[1].etatProposition").value(nullValue()))
                .andExpect(jsonPath("$[1].numeroPagePrecedent").value(nullValue()));
    }

    @Test
    void une_page_encore_a_verifier_le_reste_a_l_import_suivant() throws Exception {
        insererQuiz(3);
        importer("v2.pdf", PdfDeTest.avecTextes(ADRESSAGE)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.pages[0].etatProposition").value("A_VERIFIER"));

        importer("v3.pdf", PdfDeTest.avecTextes(SECURITE, ADRESSAGE)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroVersion").value(3))
                .andExpect(jsonPath("$.pages[0].numeroPage").value(2))
                .andExpect(jsonPath("$.pages[0].etatProposition").value("A_VERIFIER"));
    }

    @Test
    void aucun_quiz_ne_se_lance_avant_la_validation() throws Exception {
        int idQuiz = quizDe(insererQuiz(1));
        importer("v2.pdf", PdfDeTest.avecTextes(ADRESSAGE)).andExpect(status().isCreated());

        envoyer(post("/api/quiz/" + idQuiz + "/sessions")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_A_VALIDER"))
                .andExpect(jsonPath("$.error")
                        .value("Validez d'abord la position des quiz dans la nouvelle version du cours."));

        // Positions validées : le contrôle suivant s'applique, la question insérée est encore vierge.
        valider(derniereVersion()).andExpect(status().isOk());
        envoyer(post("/api/quiz/" + idQuiz + "/sessions")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("QUIZ_INCOMPLET"));
    }

    @Test
    void une_seance_preparee_ou_en_cours_refuse_l_import_mais_pas_une_seance_close() throws Exception {
        int idQuiz = quizDe(insererQuiz(1));
        jdbc.sql("INSERT INTO session_quiz (code_acces, etat, est_notee, id_quiz, id_version) "
                + "VALUES (:code, 'PREPAREE', FALSE, :quiz, :version)")
                .param("code", "UC6-" + idQuiz).param("quiz", idQuiz).param("version", idV1).update();

        for (String etat : List.of("PREPAREE", "EN_COURS")) {
            jdbc.sql("UPDATE session_quiz SET etat = :etat WHERE id_quiz = :id").param("etat", etat)
                    .param("id", idQuiz).update();
            refuse(importer("v2.pdf", PdfDeTest.pages(1)), "QUIZ_EN_SEANCE",
                    "Une séance est en cours : réessayez après sa clôture.");
        }

        jdbc.sql("UPDATE session_quiz SET etat = 'CLOTUREE' WHERE id_quiz = :id").param("id", idQuiz).update();
        importer("v2.pdf", PdfDeTest.pages(1)).andExpect(status().isCreated());
        // La séance passée garde la version qu'elle a présentée.
        assertThat(jdbc.sql("SELECT id_version FROM session_quiz WHERE id_quiz = :id").param("id", idQuiz)
                .query(Integer.class).single()).isEqualTo(idV1);
    }

    @Test
    void le_pdf_de_la_version_actuelle_et_un_cours_archive_sont_refuses(CapturedOutput logs) throws Exception {
        refuse(importer("autre-nom.pdf", pdfV1), "VERSION_IDENTIQUE", "Ce PDF est déjà la version actuelle du cours.");
        assertThat(logs.getOut()).contains("import_version_refuse");

        fixtures.archiver((long) idCours);
        refuse(importer("v2.pdf", PdfDeTest.pages(1)), "COURS_ARCHIVE",
                "Ce cours est archivé : il n'est plus modifiable.");
        valider(idV1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COURS_ARCHIVE"));
    }

    @Test
    void le_cours_d_un_autre_enseignant_est_introuvable() throws Exception {
        enseignant = fixtures.creerEnseignant();

        importer("v2.pdf", PdfDeTest.pages(1)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURS_INTROUVABLE"));
        valider(idV1).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURS_INTROUVABLE"));
        rienNAChange();
    }

    @Test
    void un_fichier_absent_vide_non_pdf_ou_corrompu_est_refuse() throws Exception {
        envoyer(multipart("/api/cours/" + idCours + "/versions")).andExpect(status().isBadRequest());
        envoyer(multipart("/api/cours/abc/versions").file(fichier(pdfV1))).andExpect(status().isBadRequest());
        importer("v2.pdf", new byte[0]).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("FICHIER_VIDE"));
        importer("v2.pdf", "du texte".getBytes()).andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("FICHIER_NON_PDF"));
        importer("v2.pdf", PdfDeTest.corrompu("x")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PDF_ILLISIBLE"));
        rienNAChange();
    }

    @Test
    void sans_connexion_401_et_sans_jeton_csrf_ou_role_enseignant_403() throws Exception {
        String valider = "/api/cours/" + idCours + "/versions/" + idV1 + "/pages/validation";
        String importer = "/api/cours/" + idCours + "/versions";

        mvc.perform(post(valider).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(multipart(importer).file(fichier(pdfV1)).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(multipart(importer).file(fichier(pdfV1))
                .with(user(enseignant.identifiant()).roles("ENSEIGNANT"))).andExpect(status().isForbidden());
        mvc.perform(post(valider).with(csrf()).with(user("admin").roles("ADMINISTRATEUR")))
                .andExpect(status().isForbidden());
        rienNAChange();
    }

    @Test
    void une_panne_apres_les_ecritures_annule_la_version_et_supprime_le_fichier_range() throws Exception {
        insererQuiz(1);
        doThrow(new DataAccessResourceFailureException("panne simulée"))
                .when(journal).actionSensible(eq("version_importee"), any());

        importer("v2.pdf", PdfDeTest.pages(1)).andExpect(status().isInternalServerError());

        rienNAChange();
    }

    private ResultActions importer(String nom, byte[] pdf) throws Exception {
        return envoyer(multipart("/api/cours/" + idCours + "/versions")
                .file(new MockMultipartFile("fichier", nom, "application/pdf", pdf)));
    }

    private ResultActions valider(int idVersion) throws Exception {
        return envoyer(post("/api/cours/" + idCours + "/versions/" + idVersion + "/pages/validation"));
    }

    private ResultActions pages(int idVersion) throws Exception {
        return envoyer(get("/api/cours/" + idCours + "/versions/" + idVersion + "/pages"));
    }

    private ResultActions envoyer(AbstractMockHttpServletRequestBuilder<?> requete) throws Exception {
        return mvc.perform(requete.with(csrf()).with(user(enseignant.identifiant()).roles("ENSEIGNANT")));
    }

    private static MockMultipartFile fichier(byte[] pdf) {
        return new MockMultipartFile("fichier", "cours.pdf", "application/pdf", pdf);
    }

    /** Insère une page de quiz (un nouveau quiz à chaque fois) et renvoie sa question. */
    private int insererQuiz(int numeroPage) throws Exception {
        return lire(envoyer(post("/api/cours/" + idCours + "/pages-quiz").contentType(MediaType.APPLICATION_JSON)
                .content("{\"idVersion\": " + idV1 + ", \"numeroPage\": " + numeroPage + ", \"ordre\": 0}"))
                .andExpect(status().isCreated()), "$.idQuestion");
    }

    private int insererClassement(int numeroPage, int ordre) throws Exception {
        int idClassement = jdbc.sql("INSERT INTO classement (nom, id_enseignant) VALUES ('Semestre 5', :id) "
                + "RETURNING id_classement").param("id", enseignant.id()).query(Integer.class).single();
        envoyer(post("/api/cours/" + idCours + "/versions/" + idV1 + "/pages").contentType(MediaType.APPLICATION_JSON)
                .content("{\"numeroPage\": " + numeroPage + ", \"ordre\": " + ordre + ", \"idClassement\": "
                        + idClassement + "}")).andExpect(status().isCreated());
        return idClassement;
    }

    private static int lire(ResultActions reponse, String chemin) throws Exception {
        return JsonPath.read(reponse.andReturn().getResponse().getContentAsString(), chemin);
    }

    private int quizDe(int idQuestion) {
        return jdbc.sql("SELECT id_quiz FROM question WHERE id_question = :id").param("id", idQuestion)
                .query(Integer.class).single();
    }

    private int derniereVersion() {
        return jdbc.sql("SELECT id_version FROM version_cours WHERE id_cours = :id ORDER BY numero DESC LIMIT 1")
                .param("id", idCours).query(Integer.class).single();
    }

    /** Question ou classement de chaque page de la version, dans l'ordre d'affichage. */
    private List<Integer> contenus(int idVersion) {
        return jdbc.sql("SELECT COALESCE(id_question, id_classement) FROM page_inseree WHERE id_version = :id "
                + "ORDER BY numero_page, ordre").param("id", idVersion).query(Integer.class).list();
    }

    private void refuse(ResultActions reponse, String code, String message) throws Exception {
        reponse.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.error").value(message));
        rienNAChange();
    }

    /** La version 1 reste la dernière et son PDF le seul fichier, temporaires compris. */
    private void rienNAChange() throws IOException {
        assertThat(derniereVersion()).isEqualTo(idV1);
        assertThat(fichiersStockes()).hasSize(1);
    }

    private static List<Path> fichiersStockes() throws IOException {
        try (Stream<Path> chemins = Files.walk(stockage)) {
            return chemins.filter(Files::isRegularFile).toList();
        }
    }
}

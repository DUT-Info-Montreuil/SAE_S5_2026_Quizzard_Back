package fr.iutmontreuil.quizzard.features.cours.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.concurrent.DelegatingSecurityContextCallable;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.cours.PdfDeTest;
import fr.iutmontreuil.quizzard.features.cours.application.ImporterVersionUseCase;
import fr.iutmontreuil.quizzard.features.cours.application.dto.ImporterVersionDto;
import fr.iutmontreuil.quizzard.features.cours.application.port.ExtracteurTextePdf;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursEnSeanceException;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionIdentiqueException;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionPerimeeException;
import fr.iutmontreuil.quizzard.features.seance.FixturesLancement;
import fr.iutmontreuil.quizzard.features.seance.FixturesLancement.QuizDeTest;
import fr.iutmontreuil.quizzard.features.seance.application.LancerQuizUseCase;
import fr.iutmontreuil.quizzard.features.seance.application.dto.LancerQuizDto;
import fr.iutmontreuil.quizzard.features.seance.domain.VersionAValiderException;

/** Import d'une version (UC6) en même temps qu'un autre import ou que le lancement d'un quiz (UC7) du même cours. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NouvelleVersionConcurrenteTest {

    @TempDir
    static Path stockage;

    @DynamicPropertySource
    static void dossierDeStockage(DynamicPropertyRegistry proprietes) {
        proprietes.add("quizzard.stockage.dossier", stockage::toString);
    }

    @Autowired
    ImporterVersionUseCase importerVersion;
    @Autowired
    LancerQuizUseCase lancerQuiz;
    @Autowired
    JdbcClient jdbc;
    @MockitoSpyBean
    ExtracteurTextePdf extracteur;

    /** Les deux opérations ont lu l'état de départ avant qu'aucune ne prenne ses verrous. */
    final CyclicBarrier depart = new CyclicBarrier(2);
    FixturesLancement fixtures;
    QuizDeTest quiz;

    @BeforeEach
    void preparer() {
        fixtures = new FixturesLancement(jdbc);
        quiz = fixtures.creerQuiz(false);
        fixtures.ajouterQcm(quiz, 2, "Quel protocole ?", null);
        // L'ancien PDF n'est pas sur le disque : le texte n'est lu qu'une fois par import, juste avant les verrous.
        doAnswer(appel -> {
            depart.await(20, TimeUnit.SECONDS);
            return appel.callRealMethod();
        }).when(extracteur).textesDesPages(any());
    }

    @AfterEach
    void nettoyer() {
        fixtures.nettoyer();
    }

    @Test
    void de_deux_imports_simultanes_du_meme_pdf_le_second_est_identique() throws Exception {
        byte[] pdf = PdfDeTest.pages(3);

        assertThat(refus(importer(pdf), importer(pdf))).singleElement().isInstanceOf(VersionIdentiqueException.class);
        assertThat(nombreDeVersions()).isEqualTo(2);
    }

    @Test
    void de_deux_imports_simultanes_de_pdf_differents_le_second_est_perime() throws Exception {
        assertThat(refus(importer(PdfDeTest.pages(3)), importer(PdfDeTest.pages(3)))).singleElement()
                .isInstanceOf(VersionPerimeeException.class);
        assertThat(nombreDeVersions()).isEqualTo(2);
    }

    @RepeatedTest(5)
    void d_un_import_et_d_un_lancement_simultanes_un_seul_reussit() throws Exception {
        Callable<?> lancement = () -> {
            depart.await(20, TimeUnit.SECONDS);
            return lancerQuiz.executer(new LancerQuizDto(quiz.idQuiz(), quiz.enseignant().id(), false));
        };

        assertThat(refus(importer(PdfDeTest.pages(3)), lancement)).singleElement()
                .isInstanceOfAny(CoursEnSeanceException.class, VersionAValiderException.class);
    }

    private Callable<?> importer(byte[] pdf) {
        return () -> importerVersion.executer(
                new ImporterVersionDto(quiz.idCours(), "v2.pdf", new ByteArrayInputStream(pdf)));
    }

    /** Exécute les deux opérations en même temps, l'enseignant étant connecté, et renvoie les exceptions levées. */
    private List<Throwable> refus(Callable<?> une, Callable<?> autre) throws InterruptedException {
        SecurityContextImpl connexion = new SecurityContextImpl(
                new TestingAuthenticationToken(quiz.enseignant().identifiant(), null, "ROLE_ENSEIGNANT"));
        List<Throwable> refus = new ArrayList<>();
        try (ExecutorService fils = Executors.newFixedThreadPool(2)) {
            List<Future<?>> resultats = new ArrayList<>();
            for (Callable<?> operation : List.of(une, autre)) {
                resultats.add(fils.submit(new DelegatingSecurityContextCallable<>(operation, connexion)));
            }
            for (Future<?> resultat : resultats) {
                try {
                    resultat.get();
                } catch (ExecutionException e) {
                    refus.add(e.getCause());
                }
            }
        }
        return refus;
    }

    private int nombreDeVersions() {
        return jdbc.sql("SELECT count(*) FROM version_cours WHERE id_cours = :id").param("id", quiz.idCours())
                .query(Integer.class).single();
    }
}

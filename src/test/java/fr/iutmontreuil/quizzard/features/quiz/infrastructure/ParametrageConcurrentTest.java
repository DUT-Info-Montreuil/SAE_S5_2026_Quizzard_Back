package fr.iutmontreuil.quizzard.features.quiz.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.quiz.application.ParametrerBaremeUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ParametrerBaremeDto;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.features.seance.FixturesLancement;
import fr.iutmontreuil.quizzard.features.seance.FixturesLancement.QuizDeTest;
import fr.iutmontreuil.quizzard.features.seance.application.LancerQuizUseCase;
import fr.iutmontreuil.quizzard.features.seance.application.dto.LancerQuizDto;

/**
 * Lancement (UC7) et paramétrage du barème (UC13) prennent le même verrou sur la ligne du quiz : un barème ne peut
 * pas changer pendant qu'une séance démarre.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ParametrageConcurrentTest {

    @Autowired
    LancerQuizUseCase lancerQuiz;
    @Autowired
    ParametrerBaremeUseCase parametrerBareme;
    @Autowired
    PlatformTransactionManager transactions;
    @Autowired
    JdbcClient jdbc;

    FixturesLancement fixtures;

    @BeforeEach
    void preparer() {
        fixtures = new FixturesLancement(jdbc);
    }

    @AfterEach
    void nettoyer() {
        fixtures.nettoyer();
    }

    @Test
    void un_parametrage_pendant_un_lancement_attend_sa_fin_puis_est_refuse() throws Exception {
        QuizDeTest quiz = fixtures.creerQuiz(false);
        Long idQuestion = fixtures.ajouterQcm(quiz, 2, "Quel protocole ?", null);
        ParametrerBaremeDto bareme = new ParametrerBaremeDto(idQuestion, quiz.enseignant().id(), 500, false, false,
                30);

        try (ExecutorService fil = Executors.newSingleThreadExecutor()) {
            Future<?>[] parametrage = new Future<?>[1];
            new TransactionTemplate(transactions).executeWithoutResult(statut -> {
                lancerQuiz.executer(new LancerQuizDto(quiz.idQuiz(), quiz.enseignant().id(), false));
                parametrage[0] = fil.submit(() -> parametrerBareme.executer(bareme));
                // Le lancement n'est pas validé : le paramétrage attend le verrou du quiz.
                assertThatThrownBy(() -> parametrage[0].get(1, TimeUnit.SECONDS))
                        .isInstanceOf(TimeoutException.class);
            });

            assertThatThrownBy(() -> parametrage[0].get(10, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(QuizEnSeanceException.class);
        }
        assertThat(jdbc.sql("SELECT points_max FROM question WHERE id_question = :id").param("id", idQuestion)
                .query(Integer.class).single()).isEqualTo(1000);
    }
}

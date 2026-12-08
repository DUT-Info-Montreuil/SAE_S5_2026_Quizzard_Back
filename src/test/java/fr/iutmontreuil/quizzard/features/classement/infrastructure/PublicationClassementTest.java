package fr.iutmontreuil.quizzard.features.classement.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.classement.application.port.DiffuseurClassement;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneClassement;
import fr.iutmontreuil.quizzard.features.seance.application.CloreQuestionUseCase;
import fr.iutmontreuil.quizzard.shared.application.evenement.QuestionCloturee;
import fr.iutmontreuil.quizzard.shared.application.port.PublicateurEvenements;

/**
 * UC12, publication du classement projeté à la clôture d'une question : événement {@link QuestionCloturee} reçu
 * après la validation de la transaction, classement lu en base, remis au diffuseur (simulé ici ; sa destination
 * STOMP est vérifiée par {@code TempsReelClassementTest}).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Sql({"/classement/seances-a-classer.sql", "/classement/etudiants-a-classer.sql"})
class PublicationClassementTest {

    private static final String CODE = "CLASSEMENT-EN-COURS";

    @MockitoBean
    DiffuseurClassement diffuseur;

    @Autowired
    PublicateurEvenements evenements;

    @Autowired
    PlatformTransactionManager transactions;

    @Autowired
    CloreQuestionUseCase cloreQuestion;

    @Autowired
    JdbcClient jdbc;

    /** Clôture de la question 2 simulée : la question 3 est encore ouverte dans le jeu de données. */
    private void publierDansUneTransaction(boolean annuler) {
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            evenements.publier(new QuestionCloturee(5000L, CODE, 5001L, 2));
            if (annuler) {
                statut.setRollbackOnly();
            }
        });
    }

    private ClassementProjete classementDiffuse() {
        ArgumentCaptor<ClassementProjete> classement = ArgumentCaptor.forClass(ClassementProjete.class);
        verify(diffuseur).diffuserClassement(eq(CODE), classement.capture());
        return classement.getValue();
    }

    @Test
    void apres_la_validation_le_classement_projete_est_diffuse() {
        publierDansUneTransaction(false);

        ClassementProjete classement = classementDiffuse();
        assertThat(classement.position()).isEqualTo(2);
        assertThat(classement.lignes()).containsExactly(
                new LigneClassement(1, "Bob", 1300, 1),
                new LigneClassement(2, "Alice", 1000, -1),
                new LigneClassement(3, "Chloé", 900, 0));
    }

    @Test
    void une_cloture_annulee_ne_publie_rien() {
        publierDansUneTransaction(true);

        verifyNoInteractions(diffuseur);
    }

    @Test
    void une_seance_close_ne_publie_rien() {
        jdbc.sql("UPDATE session_quiz SET etat = 'CLOTUREE', echeance_question = NULL WHERE id_session = 5000")
                .update();

        publierDansUneTransaction(false);

        verifyNoInteractions(diffuseur);
    }

    @Test
    void une_erreur_de_publication_ne_remonte_pas_et_est_retentee_une_fois() {
        doThrow(new IllegalStateException("panne")).when(diffuseur).diffuserClassement(anyString(), any());

        publierDansUneTransaction(false);

        verify(diffuseur, times(2)).diffuserClassement(anyString(), any());
    }

    @Test
    void clore_la_question_ouverte_par_l_uc7_diffuse_son_classement() {
        cloreQuestion.executer(5000L, 5000L);

        ClassementProjete classement = classementDiffuse();
        assertThat(classement.position()).isEqualTo(3);
        assertThat(classement.lignes().getFirst()).isEqualTo(new LigneClassement(1, "Chloé", 1900, 2));
    }
}

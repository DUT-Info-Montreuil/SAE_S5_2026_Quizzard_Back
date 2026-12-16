package fr.iutmontreuil.quizzard.features.resultat.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/** Préconditions de l'UC16 : séance terminée de l'enseignant, question à réponse libre. */
class SeanceEtQuestionACorrigerTest {

    @Test
    void une_seance_cloturee_de_l_enseignant_est_corrigeable() {
        assertThatCode(() -> new SeanceACorriger(1L, 7L, EtatSession.CLOTUREE).verifierCorrigeable(7L))
                .doesNotThrowAnyException();
    }

    @Test
    void la_seance_d_un_autre_enseignant_est_refusee_meme_terminee() {
        assertThatThrownBy(() -> new SeanceACorriger(1L, 8L, EtatSession.CLOTUREE).verifierCorrigeable(7L))
                .isInstanceOf(AccesSeanceRefuseException.class);
    }

    @Test
    void une_seance_preparee_ou_en_cours_n_est_pas_encore_corrigeable() {
        for (EtatSession etat : List.of(EtatSession.PREPAREE, EtatSession.EN_COURS)) {
            assertThatThrownBy(() -> new SeanceACorriger(1L, 7L, etat).verifierCorrigeable(7L))
                    .isInstanceOf(SeanceNonTermineeException.class)
                    .hasMessage("La correction se fait après la séance : clôturez-la d'abord.");
        }
    }

    @Test
    void seule_une_question_a_reponse_libre_se_corrige() {
        Bareme bareme = new Bareme(1000, true, false);
        assertThatCode(() -> new QuestionACorriger(1L, TypeQuestion.REPONSE_LIBRE, "?", bareme, 20, List.of())
                .verifierLibre()).doesNotThrowAnyException();
        for (TypeQuestion type : List.of(TypeQuestion.QCM, TypeQuestion.POINTS_A_RELIER)) {
            assertThatThrownBy(() -> new QuestionACorriger(1L, type, "?", bareme, 20, List.of()).verifierLibre())
                    .isInstanceOf(QuestionNonLibreException.class)
                    .hasMessage("Seules les réponses libres se corrigent.");
        }
    }
}

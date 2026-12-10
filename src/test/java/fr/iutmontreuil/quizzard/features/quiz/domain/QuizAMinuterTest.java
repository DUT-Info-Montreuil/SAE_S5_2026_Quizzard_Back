package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter.QuestionMinutee;

/** Règles de valeur de l'UC5 portées par le domaine : bornes de la durée du quiz, séance en cours, durée effective. */
class QuizAMinuterTest {

    private static final QuestionMinutee SANS_DUREE = new QuestionMinutee(1L, DureeQuestion.de(null));
    private static final QuestionMinutee AVEC_DUREE = new QuestionMinutee(2L, DureeQuestion.de(45));

    private static QuizAMinuter quiz(boolean quizEnSeance) {
        return new QuizAMinuter(10L, quizEnSeance, new DureeQuiz(20), List.of(SANS_DUREE, AVEC_DUREE));
    }

    @Test
    void la_duree_du_quiz_accepte_les_bornes_10_et_600_secondes() {
        assertThat(DureeQuiz.de(10).secondes()).isEqualTo(10);
        assertThat(DureeQuiz.de(600).secondes()).isEqualTo(600);
    }

    @Test
    void une_duree_du_quiz_hors_bornes_est_refusee_sur_le_champ_dureeParDefautSec() {
        for (int secondes : new int[] {9, 601, 0, -5}) {
            assertThatThrownBy(() -> DureeQuiz.de(secondes))
                    .isInstanceOfSatisfying(DureeInvalideException.class, e -> {
                        assertThat(e.champ()).isEqualTo("dureeParDefautSec");
                        assertThat(e.code()).isEqualTo("DUREE_INVALIDE");
                        assertThat(e.getMessage()).isEqualTo("La durée va de 10 s à 10 min.");
                    });
        }
    }

    @Test
    void une_duree_enregistree_doit_etre_positive() {
        assertThatThrownBy(() -> new DureeQuiz(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void la_duree_effective_est_celle_de_la_question_sinon_celle_du_quiz() {
        QuizAMinuter quiz = quiz(false);

        assertThat(quiz.dureeEffectiveSec(SANS_DUREE)).isEqualTo(20);
        assertThat(quiz.dureeEffectiveSec(AVEC_DUREE)).isEqualTo(45);
        assertThat(quiz.nbQuestionsALaDureeDuQuiz()).isEqualTo(1);
    }

    @Test
    void changer_la_duree_du_quiz_change_seulement_les_questions_sans_duree_propre() {
        QuizAMinuter quiz = quiz(false);

        assertThat(quiz.definirDureeParDefaut(DureeQuiz.de(30))).isTrue();

        assertThat(quiz.dureeParDefaut().secondes()).isEqualTo(30);
        assertThat(quiz.dureeEffectiveSec(SANS_DUREE)).isEqualTo(30);
        assertThat(quiz.dureeEffectiveSec(AVEC_DUREE)).isEqualTo(45);
    }

    @Test
    void la_meme_duree_ne_demande_aucune_ecriture() {
        assertThat(quiz(false).definirDureeParDefaut(DureeQuiz.de(20))).isFalse();
    }

    @Test
    void un_quiz_en_seance_se_lit_mais_refuse_une_nouvelle_duree() {
        QuizAMinuter quiz = quiz(true);

        assertThat(quiz.estModifiable()).isFalse();
        assertThatThrownBy(() -> quiz.definirDureeParDefaut(DureeQuiz.de(30)))
                .isInstanceOf(QuizEnSeanceException.class);
        assertThat(quiz.dureeParDefaut().secondes()).isEqualTo(20);
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Règles de valeur de l'UC13 portées par le domaine : durée, séance en cours, points partiels selon le type. */
class QuestionAParametrerTest {

    private static final Bareme PAR_DEFAUT = new Bareme(1000, true, false);

    private static QuestionAParametrer question(TypeQuestion type, boolean quizEnSeance) {
        return new QuestionAParametrer(1L, 2L, type, quizEnSeance, 20, PAR_DEFAUT, DureeQuestion.de(null));
    }

    @Test
    void une_duree_vide_reprend_celle_du_quiz() {
        DureeQuestion duree = DureeQuestion.de(null);

        assertThat(duree.estCelleDuQuiz()).isTrue();
        assertThat(question(TypeQuestion.QCM, false).dureeEffectiveSec()).isEqualTo(20);
    }

    @Test
    void la_duree_accepte_les_bornes_10_et_600_secondes() {
        assertThat(DureeQuestion.de(10).secondes()).isEqualTo(10);
        assertThat(DureeQuestion.de(600).estCelleDuQuiz()).isFalse();
    }

    @Test
    void une_duree_hors_bornes_est_refusee_sur_le_champ_dureeSec() {
        assertThatThrownBy(() -> DureeQuestion.de(9))
                .isInstanceOfSatisfying(DureeInvalideException.class, e -> {
                    assertThat(e.champ()).isEqualTo("dureeSec");
                    assertThat(e.code()).isEqualTo("DUREE_INVALIDE");
                });
        assertThatThrownBy(() -> DureeQuestion.de(601)).isInstanceOf(DureeInvalideException.class);
    }

    @Test
    void une_question_dont_le_quiz_est_en_seance_n_est_pas_modifiable() {
        assertThatThrownBy(() -> question(TypeQuestion.QCM, true).verifierModifiable())
                .isInstanceOf(QuizEnSeanceException.class)
                .hasMessage("Ce quiz est en cours de séance : réessayez après sa clôture.");
        assertThatNoException().isThrownBy(() -> question(TypeQuestion.QCM, false).verifierModifiable());
    }

    @Test
    void parametrer_applique_le_bareme_et_la_duree_propre() {
        QuestionAParametrer question = question(TypeQuestion.POINTS_A_RELIER, false);

        question.parametrer(new Bareme(500, false, true), DureeQuestion.de(45));

        assertThat(question.bareme()).isEqualTo(new Bareme(500, false, true));
        assertThat(question.duree().secondes()).isEqualTo(45);
        assertThat(question.dureeEffectiveSec()).isEqualTo(45);
    }

    @Test
    void une_reponse_libre_refuse_les_points_partiels_et_garde_son_bareme() {
        QuestionAParametrer question = question(TypeQuestion.REPONSE_LIBRE, false);

        assertThatThrownBy(() -> question.parametrer(new Bareme(800, true, true), DureeQuestion.de(30)))
                .isInstanceOfSatisfying(BaremeInvalideException.class,
                        e -> assertThat(e.champ()).isEqualTo("pointsPartiels"));
        assertThat(question.bareme()).isEqualTo(PAR_DEFAUT);
        assertThat(question.duree().estCelleDuQuiz()).isTrue();
    }

    @Test
    void une_reponse_libre_accepte_un_bareme_sans_points_partiels() {
        QuestionAParametrer question = question(TypeQuestion.REPONSE_LIBRE, false);

        question.parametrer(new Bareme(0, false, false), DureeQuestion.de(null));

        assertThat(question.bareme().pointsMax()).isZero();
    }
}

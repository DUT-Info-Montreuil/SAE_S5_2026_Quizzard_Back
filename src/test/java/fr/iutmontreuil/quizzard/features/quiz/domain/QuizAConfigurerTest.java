package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Application du déroulé à un quiz (UC14) : propriété des questions, cohérence du passage, mode modifié. */
class QuizAConfigurerTest {

    private static final SequenceEcrans CLASSEMENT_A_10_S = new SequenceEcrans(List.of(
            new EcranIntermediaire(TypeEcran.BONNE_REPONSE, 1, 0, Map.of()),
            new EcranIntermediaire(TypeEcran.CLASSEMENT, 2, 10, Map.of("nbLignes", 5))));

    private static QuizAConfigurer quiz(boolean enSeance) {
        return new QuizAConfigurer(7L, enSeance, Deroule.PAR_DEFAUT,
                Map.of(1L, SequenceEcrans.PAR_DEFAUT, 2L, CLASSEMENT_A_10_S, 3L, SequenceEcrans.VIDE));
    }

    private static Deroule automatique(int delai) {
        return new Deroule(false, PassageQuestion.de(true, delai), AffichageCours.PROJETE_SEUL);
    }

    @Test
    void un_quiz_en_seance_n_est_pas_modifiable() {
        assertThatThrownBy(() -> quiz(true).verifierModifiable()).isInstanceOf(QuizEnSeanceException.class);
        assertThat(quiz(true).estModifiable()).isFalse();
        quiz(false).verifierModifiable();
    }

    @Test
    void une_question_hors_du_quiz_est_introuvable() {
        assertThatThrownBy(() -> quiz(false).configurer(Deroule.PAR_DEFAUT, Map.of(99L, SequenceEcrans.VIDE)))
                .isInstanceOf(QuestionIntrouvableException.class);
    }

    @Test
    void le_passage_automatique_laisse_3_s_au_dernier_ecran_de_chaque_question_meme_non_envoyee() {
        QuizAConfigurer quiz = quiz(false);

        assertThatThrownBy(() -> quiz.configurer(automatique(12), Map.of()))
                .isInstanceOfSatisfying(DerouleIncoherentException.class, e -> {
                    assertThat(e.minimumSec()).isEqualTo(13);
                    assertThat(e.champ()).isEqualTo("delaiPassageAutoSec");
                    assertThat(e.getMessage()).contains("au moins 13 s");
                });
        assertThat(quiz.deroule()).as("rien n'est appliqué").isEqualTo(Deroule.PAR_DEFAUT);

        quiz.configurer(automatique(13), Map.of());
        assertThat(quiz.deroule().passage().delaiSec()).isEqualTo(13);
    }

    @Test
    void les_ecrans_envoyes_remplacent_ceux_enregistres_pour_le_controle_du_passage() {
        QuizAConfigurer quiz = quiz(false);

        quiz.configurer(automatique(6), Map.of(2L, SequenceEcrans.PAR_DEFAUT));

        assertThat(quiz.sequences().get(2L)).isEqualTo(SequenceEcrans.PAR_DEFAUT);
        assertThat(quiz.sequencesModifiees()).containsOnlyKeys(2L);
    }

    @Test
    void seules_les_sequences_qui_changent_sont_a_reecrire() {
        QuizAConfigurer quiz = quiz(false);

        quiz.configurer(Deroule.PAR_DEFAUT, Map.of(1L, SequenceEcrans.PAR_DEFAUT, 3L, CLASSEMENT_A_10_S));

        assertThat(quiz.sequencesModifiees()).containsOnlyKeys(3L);
    }

    @Test
    void le_changement_de_mode_note_est_signale() {
        QuizAConfigurer quiz = quiz(false);
        Deroule note = new Deroule(true, PassageQuestion.manuel(), AffichageCours.PROJETE_SEUL);

        assertThat(quiz.configurer(note, Map.of())).isTrue();
        assertThat(quiz.configurer(note, Map.of())).as("mêmes valeurs : rien ne change").isFalse();
        assertThat(quiz.deroule().estNote()).isTrue();
    }
}

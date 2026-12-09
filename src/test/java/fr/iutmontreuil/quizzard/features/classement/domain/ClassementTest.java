package fr.iutmontreuil.quizzard.features.classement.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Invariants d'un classement (UC10) : nom, au moins un quiz, liaison et déliaison. */
class ClassementTest {

    @Test
    void un_classement_relie_ses_quiz_sans_doublon_et_retire_les_espaces_du_nom() {
        Classement c = Classement.creer(7L, "  Semestre 5  ", List.of(3L, 1L, 3L));

        assertThat(c.nom()).isEqualTo("Semestre 5");
        assertThat(c.idQuiz()).containsExactly(1L, 3L);
        assertThat(c.idClassement()).isNull();
        assertThat(c.cumule()).isTrue();
    }

    @Test
    void un_classement_d_un_seul_quiz_est_simple() {
        assertThat(Classement.creer(7L, "Quiz 1", List.of(1L)).cumule()).isFalse();
    }

    @Test
    void un_nom_absent_vide_ou_trop_long_est_refuse() {
        assertThatThrownBy(() -> Classement.creer(7L, null, List.of(1L)))
                .isInstanceOf(NomClassementInvalideException.class);
        assertThatThrownBy(() -> Classement.creer(7L, "   ", List.of(1L)))
                .isInstanceOf(NomClassementInvalideException.class)
                .extracting("champ").isEqualTo("nom");
        assertThatThrownBy(() -> Classement.creer(7L, "x".repeat(151), List.of(1L)))
                .isInstanceOf(NomClassementInvalideException.class);
        assertThat(Classement.creer(7L, "x".repeat(150), List.of(1L)).nom()).hasSize(150);
    }

    @Test
    void au_moins_un_quiz_doit_etre_relie() {
        assertThatThrownBy(() -> Classement.creer(7L, "Vide", List.of()))
                .isInstanceOf(ClassementSansQuizException.class)
                .extracting("champ").isEqualTo("idQuiz");
        assertThatThrownBy(() -> Classement.creer(7L, "Vide", null))
                .isInstanceOf(ClassementSansQuizException.class);
    }

    @Test
    void un_identifiant_de_quiz_nul_est_une_erreur_de_programmation() {
        assertThatThrownBy(() -> Classement.creer(7L, "Nul", Arrays.asList(1L, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void modifier_renomme_et_dit_quels_quiz_sont_relies_ou_delies() {
        Classement c = Classement.existant(5L, 7L, "Ancien", List.of(1L, 2L));

        Classement.ChangementQuiz changement = c.modifier(" Nouveau ", List.of(2L, 3L, 4L));

        assertThat(c.nom()).isEqualTo("Nouveau");
        assertThat(c.idQuiz()).containsExactly(2L, 3L, 4L);
        assertThat(changement.relies()).containsExactly(3L, 4L);
        assertThat(changement.delies()).containsExactly(1L);
    }

    @Test
    void modifier_sans_quiz_est_refuse_et_ne_change_rien() {
        Classement c = Classement.existant(5L, 7L, "Ancien", List.of(1L));

        assertThatThrownBy(() -> c.modifier("Nouveau", List.of())).isInstanceOf(ClassementSansQuizException.class);
        assertThat(c.nom()).isEqualTo("Ancien");
        assertThat(c.idQuiz()).containsExactly(1L);
    }

    @Test
    void un_classement_ne_recoit_son_identifiant_qu_une_fois() {
        Classement c = Classement.creer(7L, "A", List.of(1L));
        c.identifier(9L);

        assertThat(c.idClassement()).isEqualTo(9L);
        assertThatThrownBy(() -> c.identifier(10L)).isInstanceOf(IllegalStateException.class);
    }
}

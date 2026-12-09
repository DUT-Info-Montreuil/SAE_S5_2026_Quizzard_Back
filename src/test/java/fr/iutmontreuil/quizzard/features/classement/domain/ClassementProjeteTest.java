package fr.iutmontreuil.quizzard.features.classement.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;

/** Classement projeté : dernière clôture, question ouverte ignorée, évolution, cas sans clôture. */
class ClassementProjeteTest {

    private static final LocalDateTime ENTREE = LocalDateTime.of(2026, 12, 7, 10, 0);
    private static final List<Long> QUESTIONS = List.of(11L, 12L, 13L);

    private static SeanceAClasser seance(int position, boolean ouverte) {
        return new SeanceAClasser(1L, 7L, "Quiz 1", position, ouverte, QUESTIONS);
    }

    private static ScoreAClasser score(long id, String pseudo, int total, int pointsOuverte, int pointsDerniere) {
        return new ScoreAClasser(id, pseudo, total, 1000, ENTREE.plusSeconds(id), pointsOuverte, 0, true,
                pointsDerniere, 0);
    }

    @Test
    void sans_question_ouverte_la_derniere_cloture_est_la_position_courante() {
        SeanceAClasser s = seance(2, false);
        assertThat(s.positionDerniereCloture()).isEqualTo(2);
        assertThat(s.idQuestionDerniereCloture()).isEqualTo(12L);
        assertThat(s.idQuestionOuverte()).isNull();
    }

    @Test
    void avec_une_question_ouverte_la_derniere_cloture_est_la_precedente() {
        SeanceAClasser s = seance(2, true);
        assertThat(s.positionDerniereCloture()).isEqualTo(1);
        assertThat(s.idQuestionDerniereCloture()).isEqualTo(11L);
        assertThat(s.idQuestionOuverte()).isEqualTo(12L);
    }

    @Test
    void avant_toute_cloture_les_lignes_sont_vides() {
        ClassementProjete c = ClassementProjete.calculer(seance(1, true), List.of(score(1, "Alice", 500, 500, 0)));
        assertThat(c.position()).isZero();
        assertThat(c.nombreParticipants()).isEqualTo(1);
        assertThat(c.lignes()).isEmpty();
        assertThat(seance(0, false).idQuestionDerniereCloture()).isNull();
    }

    @Test
    void les_points_de_la_question_ouverte_ne_comptent_pas_et_l_evolution_suit_la_question_close() {
        // Avant Q2 : Alice 1000, Bob 500. Après Q2 : Alice 1000, Bob 1300. Chloé gagne 1000 à Q3, encore ouverte.
        ClassementProjete c = ClassementProjete.calculer(seance(3, true), List.of(
                score(1, "Alice", 1000, 0, 0),
                score(2, "Bob", 1300, 0, 800),
                score(3, "Chloé", 1900, 1000, 900)));

        assertThat(c.position()).isEqualTo(2);
        assertThat(c.cumule()).isFalse();
        assertThat(c.titre()).isEqualTo("Quiz 1");
        assertThat(c.lignes()).containsExactly(
                new LigneClassement(1, "Bob", 1300, 1),
                new LigneClassement(2, "Alice", 1000, -1),
                new LigneClassement(3, "Chloé", 900, 0));
    }

    @Test
    void a_la_premiere_cloture_l_evolution_vaut_zero() {
        ClassementProjete c = ClassementProjete.calculer(seance(1, false), List.of(
                score(1, "Alice", 200, 0, 200), score(2, "Bob", 900, 0, 900)));
        assertThat(c.lignes()).extracting(LigneClassement::evolution).containsOnly(0);
        assertThat(c.lignes()).extracting(LigneClassement::pseudonyme).containsExactly("Bob", "Alice");
    }

    @Test
    void une_seance_d_un_autre_enseignant_est_refusee() {
        assertThatThrownBy(() -> seance(1, false).verifierProprietaire(99L))
                .isInstanceOf(AccesSeanceRefuseException.class);
    }
}

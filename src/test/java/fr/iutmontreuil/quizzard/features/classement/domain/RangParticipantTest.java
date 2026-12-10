package fr.iutmontreuil.quizzard.features.classement.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantInvalideException;

/** Rang d'un seul participant (UC12) : mêmes rangs et évolutions que le classement projeté, sans les autres lignes. */
class RangParticipantTest {

    private static final LocalDateTime ENTREE = LocalDateTime.of(2026, 12, 7, 10, 0);
    private static final List<Long> QUESTIONS = List.of(11L, 12L, 13L);

    private static SeanceAClasser seance(int position, boolean ouverte) {
        return new SeanceAClasser(1L, 7L, "Quiz 1", position, ouverte, QUESTIONS);
    }

    private static ScoreAClasser score(long id, String pseudo, int total, int pointsOuverte, int pointsDerniere) {
        return new ScoreAClasser(id, pseudo, total, 1000, ENTREE.plusSeconds(id), pointsOuverte, 0, true,
                pointsDerniere, 0);
    }

    /** Avant Q2 : Alice 1000, Bob 500, Chloé 0. Après Q2 : Bob 1300, Alice 1000, Chloé 900. Q3 ouverte. */
    private static List<ScoreAClasser> scores() {
        return List.of(
                score(1, "Alice", 1000, 0, 0),
                score(2, "Bob", 1300, 0, 800),
                score(3, "Chloé", 1900, 1000, 900));
    }

    @Test
    void l_etudiant_recoit_sa_ligne_a_la_derniere_question_close() {
        assertThat(RangParticipant.calculer(seance(3, true), scores(), 2L))
                .isEqualTo(new RangParticipant(2, 1, 3, 1, 800, 1300));
        assertThat(RangParticipant.calculer(seance(3, true), scores(), 1L))
                .isEqualTo(new RangParticipant(2, 2, 3, -1, 0, 1000));
    }

    @Test
    void les_points_de_la_question_ouverte_ne_comptent_pas() {
        assertThat(RangParticipant.calculer(seance(3, true), scores(), 3L))
                .isEqualTo(new RangParticipant(2, 3, 3, 0, 900, 900));
    }

    @Test
    void le_rang_est_celui_du_classement_projete() {
        ClassementProjete projete = ClassementProjete.calculer(seance(3, true), scores());

        for (LigneClassement ligne : projete.lignes()) {
            long id = switch (ligne.pseudonyme()) {
                case "Alice" -> 1L;
                case "Bob" -> 2L;
                default -> 3L;
            };
            RangParticipant rang = RangParticipant.calculer(seance(3, true), scores(), id);
            assertThat(rang.rang()).isEqualTo(ligne.rang());
            assertThat(rang.evolution()).isEqualTo(ligne.evolution());
            assertThat(rang.scoreTotal()).isEqualTo(ligne.scoreTotal());
        }
    }

    @Test
    void les_ex_aequo_partagent_le_meme_rang_et_le_rang_suivant_est_saute() {
        // Zoé et Alice à 1000, Bob à 400 : 1, 1, 3.
        List<ScoreAClasser> egalite = List.of(score(1, "Zoé", 1000, 0, 500), score(2, "Alice", 1000, 0, 500),
                score(3, "Bob", 400, 0, 400));

        assertThat(RangParticipant.calculer(seance(3, false), egalite, 1L).rang()).isEqualTo(1);
        assertThat(RangParticipant.calculer(seance(3, false), egalite, 2L).rang()).isEqualTo(1);
        assertThat(RangParticipant.calculer(seance(3, false), egalite, 3L).rang()).isEqualTo(3);
    }

    @Test
    void le_classement_projete_affiche_les_ex_aequo_dans_l_ordre_alphabetique() {
        ClassementProjete projete = ClassementProjete.calculer(seance(3, false), List.of(
                score(1, "Zoé", 1000, 0, 500), score(2, "Bob", 400, 0, 400), score(3, "Alice", 1000, 0, 500)));

        assertThat(projete.lignes()).extracting(LigneClassement::pseudonyme).containsExactly("Alice", "Zoé", "Bob");
        assertThat(projete.lignes()).extracting(LigneClassement::rang).containsExactly(1, 1, 3);
    }

    @Test
    void avant_la_premiere_cloture_le_rang_est_nul() {
        RangParticipant rang = RangParticipant.calculer(seance(1, true),
                List.of(score(1, "Alice", 500, 500, 0), score(2, "Bob", 0, 0, 0)), 1L);

        assertThat(rang).isEqualTo(new RangParticipant(0, null, 2, 0, 0, 0));
    }

    @Test
    void un_participant_absent_des_scores_est_refuse() {
        assertThatThrownBy(() -> RangParticipant.calculer(seance(3, true), scores(), 99L))
                .isInstanceOf(ParticipantInvalideException.class);
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance.Rang;

class ClassementDeSeanceTest {

    private static final LocalDateTime ARRIVEE = LocalDateTime.of(2026, 11, 25, 14, 0);

    @Test
    void le_score_le_plus_haut_passe_devant() {
        Map<Long, Rang> rangs = ClassementDeSeance.apresQuestion(
                List.of(score(1, "Alice", 500), score(2, "Bob", 900)), true);

        assertThat(rangs.get(2L).rang()).isEqualTo(1);
        assertThat(rangs.get(1L).rang()).isEqualTo(2);
    }

    @Test
    void les_ex_aequo_partagent_le_meme_rang_et_le_rang_suivant_est_saute() {
        // 900, 500, 500, 300 : 1, 2, 2, 4 (règle du client du 09/12/2026). Ni le temps de réponse ni l'ordre d'arrivée ne comptent.
        Map<Long, Rang> rangs = ClassementDeSeance.apresQuestion(List.of(
                new ScoreParticipant(1L, "Zoé", 500, 1000, ARRIVEE, false, 0, 0),
                new ScoreParticipant(2L, "Bob", 500, 9000, ARRIVEE.plusSeconds(2), false, 0, 0),
                new ScoreParticipant(3L, "Marc", 900, 5000, ARRIVEE.plusSeconds(3), false, 0, 0),
                new ScoreParticipant(4L, "Alice", 300, 4000, ARRIVEE.plusSeconds(1), false, 0, 0)), true);

        assertThat(rangs.get(3L).rang()).as("Marc").isEqualTo(1);
        assertThat(rangs.get(1L).rang()).as("Zoé").isEqualTo(2);
        assertThat(rangs.get(2L).rang()).as("Bob").isEqualTo(2);
        assertThat(rangs.get(4L).rang()).as("Alice").isEqualTo(4);
    }

    @Test
    void deux_groupes_d_ex_aequo_donnent_1_1_3_3() {
        Map<Long, Integer> rangs = ClassementDeSeance.rangsALaDerniereCloture(List.of(
                score(1, "Alice", 900), score(2, "Bob", 900), score(3, "Chloé", 500), score(4, "Dan", 500)), false);

        assertThat(rangs).containsEntry(1L, 1).containsEntry(2L, 1).containsEntry(3L, 3).containsEntry(4L, 3);
    }

    @Test
    void des_ex_aequo_qui_se_forment_devant_ne_font_pas_changer_le_rang_de_ceux_qui_suivent() {
        // Avant la question : Alice (900) 1re, Bob (800) 2e, Chloé (300) 3e. Bob gagne 100 points et rejoint Alice :
        // 1, 1, 3. Chloé reste 3e (évolution 0) ; avec des rangs sans trou, elle serait passée 2e.
        Map<Long, Rang> rangs = ClassementDeSeance.apresQuestion(List.of(
                new ScoreParticipant(1L, "Alice", 900, 3000, ARRIVEE, false, 0, 0),
                new ScoreParticipant(2L, "Bob", 900, 5000, ARRIVEE.plusSeconds(1), true, 100, 2000),
                new ScoreParticipant(3L, "Chloé", 300, 4000, ARRIVEE.plusSeconds(2), false, 0, 0)), false);

        assertThat(rangs.get(1L)).isEqualTo(new Rang(1, 0));
        assertThat(rangs.get(2L)).isEqualTo(new Rang(1, 1));
        assertThat(rangs.get(3L)).isEqualTo(new Rang(3, 0));
    }

    @Test
    void tous_a_egalite_tous_premiers() {
        Map<Long, Integer> rangs = ClassementDeSeance.rangsALaDerniereCloture(List.of(
                score(1, "Alice", 500), score(2, "Bob", 500), score(3, "Chloé", 500)), false);

        assertThat(rangs.values()).containsOnly(1);
    }

    @Test
    void les_ex_aequo_s_affichent_dans_l_ordre_alphabetique_accents_a_leur_lettre_sans_tenir_compte_de_la_casse() {
        List<String> pseudonymes = new java.util.ArrayList<>(List.of("zoé", "Fanny", "Élodie", "Eddy", "alice"));

        pseudonymes.sort(ClassementDeSeance.ORDRE_DES_PSEUDONYMES);

        assertThat(pseudonymes).containsExactly("alice", "Eddy", "Élodie", "Fanny", "zoé");
    }

    @Test
    void rejoindre_un_ex_aequo_fait_gagner_des_places_sans_en_faire_perdre() {
        // Avant la question : Bob (800) 1er, Alice (500) 2e. Alice gagne 300 points : ex aequo, tous deux 1ers.
        Map<Long, Rang> rangs = ClassementDeSeance.apresQuestion(List.of(
                new ScoreParticipant(1L, "Bob", 800, 3000, ARRIVEE, false, 0, 0),
                new ScoreParticipant(2L, "Alice", 800, 5000, ARRIVEE.plusSeconds(1), true, 300, 2000)), false);

        assertThat(rangs.get(2L)).isEqualTo(new Rang(1, 1));
        assertThat(rangs.get(1L)).isEqualTo(new Rang(1, 0));
    }

    @Test
    void le_pseudonyme_n_apparait_pas_dans_le_texte_d_un_score() {
        assertThat(score(1, "Alice", 500).toString()).doesNotContain("Alice").contains("idParticipant=1");
    }

    @Test
    void la_premiere_question_n_a_pas_d_evolution() {
        Map<Long, Rang> rangs = ClassementDeSeance.apresQuestion(
                List.of(score(1, "Alice", 0), score(2, "Bob", 900)), true);

        assertThat(rangs.values()).extracting(Rang::evolution).containsOnly(0);
    }

    @Test
    void l_evolution_compte_les_places_gagnees_depuis_la_question_precedente() {
        // Avant la question : 1 (800 points) devant 2 (500). Le 2 gagne 600 points et passe devant.
        Map<Long, Rang> rangs = ClassementDeSeance.apresQuestion(List.of(
                new ScoreParticipant(1L, "Alice", 800, 3000, ARRIVEE, false, 0, 0),
                new ScoreParticipant(2L, "Bob", 1100, 5000, ARRIVEE.plusSeconds(1), true, 600, 2000)), false);

        assertThat(rangs.get(2L)).isEqualTo(new Rang(1, 1));
        assertThat(rangs.get(1L)).isEqualTo(new Rang(2, -1));
    }

    @Test
    void une_seance_sans_participant_n_a_pas_de_rang() {
        assertThat(ClassementDeSeance.apresQuestion(List.of(), false)).isEmpty();
    }

    @Test
    void pendant_une_question_ouverte_le_rang_ne_compte_ni_ses_points_ni_son_temps() {
        // 1 a gagné 800 points sur la question ouverte : sans eux, 2 reste devant.
        List<ScoreParticipant> scores = List.of(
                new ScoreParticipant(1L, "Alice", 1300, 9000, ARRIVEE, true, 800, 2000),
                new ScoreParticipant(2L, "Bob", 900, 7000, ARRIVEE.plusSeconds(1), false, 0, 0));

        assertThat(ClassementDeSeance.rangsALaDerniereCloture(scores, true)).containsEntry(2L, 1).containsEntry(1L, 2);
        assertThat(ClassementDeSeance.rangsALaDerniereCloture(scores, false)).containsEntry(1L, 1).containsEntry(2L, 2);
        assertThat(ClassementDeSeance.scoreALaDerniereCloture(scores.getFirst(), true)).isEqualTo(500);
        assertThat(ClassementDeSeance.scoreALaDerniereCloture(scores.getFirst(), false)).isEqualTo(1300);
    }

    private static ScoreParticipant score(long id, String pseudonyme, int total) {
        return new ScoreParticipant(id, pseudonyme, total, 1000, ARRIVEE.plusSeconds(id), false, 0, 0);
    }
}

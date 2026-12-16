package fr.iutmontreuil.quizzard.features.classement.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Calcul des lignes d'un classement enregistré (UC10) : cumul, reconnaissance des personnes, départage. */
class ClassementCumuleTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 1, 10, 0);

    private static Participation note(long quiz, long session, String ldap, String pseudo, int score, long temps,
                                      int minutes) {
        return new Participation(quiz, session, ldap, pseudo, score, temps, T0.plusMinutes(minutes));
    }

    private static Participation libre(long quiz, long session, String pseudo, int score, long temps, int minutes) {
        return note(quiz, session, null, pseudo, score, temps, minutes);
    }

    @Test
    void sans_seance_close_le_classement_est_vide() {
        ClassementCumule c = ClassementCumule.calculer(List.of());

        assertThat(c.nombreParticipants()).isZero();
        assertThat(c.lignes()).isEmpty();
    }

    @Test
    void les_scores_d_une_meme_personne_s_additionnent_d_un_quiz_a_l_autre() {
        ClassementCumule c = ClassementCumule.calculer(List.of(
                libre(1, 10, "Alice", 1000, 3000, 0),
                libre(1, 10, "Bob", 800, 3000, 1),
                libre(2, 20, "Alice", 500, 3000, 60),
                libre(2, 20, "Chloé", 1400, 3000, 61)));

        assertThat(c.nombreParticipants()).isEqualTo(3);
        assertThat(c.lignes()).extracting(LigneCumulee::pseudonyme).containsExactly("Alice", "Chloé", "Bob");
        assertThat(c.lignes()).extracting(LigneCumulee::scoreTotal).containsExactly(1500, 1400, 800);
        assertThat(c.lignes()).extracting(LigneCumulee::rang).containsExactly(1, 2, 3);
        assertThat(c.lignes()).extracting(LigneCumulee::nombreSeances).containsExactly(2, 1, 1);
    }

    @Test
    void en_quiz_note_l_identifiant_ldap_reconnait_la_personne_meme_si_elle_change_de_pseudonyme() {
        ClassementCumule c = ClassementCumule.calculer(List.of(
                note(1, 10, "alice.l", "Alice", 1000, 0, 0),
                note(1, 11, "ALICE.L", "Lili", 500, 0, 120)));

        assertThat(c.lignes()).singleElement().satisfies(l -> {
            assertThat(l.scoreTotal()).isEqualTo(1500);
            assertThat(l.pseudonyme()).as("pseudonyme de la séance la plus récente").isEqualTo("Lili");
        });
    }

    @Test
    void deux_etudiants_ldap_de_meme_pseudonyme_restent_distincts() {
        ClassementCumule c = ClassementCumule.calculer(List.of(
                note(1, 10, "alice.l", "Max", 1000, 0, 0),
                note(1, 11, "bob.l", "Max", 500, 0, 120)));

        assertThat(c.nombreParticipants()).isEqualTo(2);
    }

    @Test
    void en_quiz_non_note_le_pseudonyme_reconnait_la_personne_sans_tenir_compte_de_la_casse() {
        ClassementCumule c = ClassementCumule.calculer(List.of(
                libre(1, 10, "Bob", 300, 0, 0),
                libre(2, 20, " bob", 200, 0, 60)));

        assertThat(c.lignes()).singleElement().extracting(LigneCumulee::scoreTotal).isEqualTo(500);
    }

    @Test
    void deux_ex_aequo_en_tete_partagent_le_rang_1_et_le_suivant_prend_le_rang_3() {
        ClassementCumule c = ClassementCumule.calculer(List.of(
                libre(1, 10, "Zoé", 1000, 9000, 0),
                libre(1, 10, "Léo", 400, 1000, 1),
                libre(1, 10, "adam", 1000, 2000, 5)));

        assertThat(c.lignes()).extracting(LigneCumulee::pseudonyme).containsExactly("adam", "Zoé", "Léo");
        assertThat(c.lignes()).extracting(LigneCumulee::rang).containsExactly(1, 1, 3);
    }

    @Test
    void a_score_egal_ni_le_temps_ni_l_arrivee_ne_departagent_les_ex_aequo_ranges_par_pseudonyme() {
        ClassementCumule c = ClassementCumule.calculer(List.of(
                libre(1, 10, "Max", 1000, 9000, 0),
                libre(1, 10, "Élodie", 1000, 2000, 5),
                libre(1, 10, "Eddy", 1000, 1000, 9),
                libre(1, 10, "Noa", 200, 500, 1)));

        assertThat(c.lignes()).extracting(LigneCumulee::pseudonyme).containsExactly("Eddy", "Élodie", "Max", "Noa");
        assertThat(c.lignes()).extracting(LigneCumulee::rang).containsExactly(1, 1, 1, 4);
    }

    @Test
    void les_personnes_distinctes_suivent_la_meme_regle_de_reconnaissance() {
        assertThat(ClassementCumule.personnesDistinctes(List.of(
                libre(1, 10, "Bob", 0, 0, 0),
                libre(1, 11, "BOB", 0, 0, 0),
                note(1, 12, "bob.l", "Bob", 0, 0, 0)))).isEqualTo(2);
    }

    @Test
    void une_participation_ne_montre_ni_pseudonyme_ni_identifiant_dans_les_logs() {
        assertThat(note(1, 10, "alice.l", "Alice", 10, 0, 0).toString())
                .doesNotContain("alice.l").doesNotContain("Alice");
    }
}

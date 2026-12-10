package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Réglages du quiz (UC14, éléments 14, 15 et 17 de E3). */
class DerouleTest {

    private static void refuse(Runnable action, String champ) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(DerouleInvalideException.class, e -> {
                    assertThat(e.champ()).isEqualTo(champ);
                    assertThat(e.code()).isEqualTo("DEROULE_INVALIDE");
                });
    }

    @Test
    void le_passage_manuel_n_a_pas_de_delai() {
        assertThat(PassageQuestion.de(false, null)).isEqualTo(PassageQuestion.manuel());
        refuse(() -> PassageQuestion.de(false, 10), "delaiPassageAutoSec");
    }

    @Test
    void le_passage_automatique_exige_un_delai_de_3_a_60_s() {
        assertThat(PassageQuestion.de(true, 3)).isEqualTo(new PassageQuestion(true, 3));
        assertThat(PassageQuestion.de(true, 60).delaiSec()).isEqualTo(60);
        refuse(() -> PassageQuestion.de(true, null), "delaiPassageAutoSec");
        refuse(() -> PassageQuestion.de(true, 2), "delaiPassageAutoSec");
        refuse(() -> PassageQuestion.de(true, 61), "delaiPassageAutoSec");
    }

    @Test
    void l_affichage_du_cours_est_projete_seul_ou_aussi_etudiants() {
        assertThat(Deroule.creer(true, PassageQuestion.manuel(), "AUSSI_ETUDIANTS").affichageCours())
                .isEqualTo(AffichageCours.AUSSI_ETUDIANTS);
        refuse(() -> Deroule.creer(false, PassageQuestion.manuel(), "TELEPHONES"), "affichageCours");
        refuse(() -> Deroule.creer(false, PassageQuestion.manuel(), "projete_seul"), "affichageCours");
        refuse(() -> Deroule.creer(false, PassageQuestion.manuel(), null), "affichageCours");
    }

    @Test
    void le_deroule_par_defaut_est_non_note_manuel_et_projete_seul() {
        assertThat(Deroule.PAR_DEFAUT).isEqualTo(new Deroule(false, new PassageQuestion(false, null),
                AffichageCours.PROJETE_SEUL));
    }
}

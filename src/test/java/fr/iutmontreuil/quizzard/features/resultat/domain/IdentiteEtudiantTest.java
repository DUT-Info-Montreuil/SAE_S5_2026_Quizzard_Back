package fr.iutmontreuil.quizzard.features.resultat.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Libellé de l'identité affiché par E10 (UC17) et masquage dans les logs. */
class IdentiteEtudiantTest {

    @Test
    void le_libelle_reunit_ce_qui_est_connu() {
        assertThat(new IdentiteEtudiant("Camille", "Roux", "croux").libelle()).isEqualTo("Camille Roux (croux)");
        assertThat(new IdentiteEtudiant("Camille", "Roux", null).libelle()).isEqualTo("Camille Roux");
        assertThat(new IdentiteEtudiant(null, "Roux", " ").libelle()).isEqualTo("Roux");
        assertThat(new IdentiteEtudiant(null, null, "croux").libelle()).isEqualTo("croux");
    }

    @Test
    void sans_aucune_valeur_connue_il_n_y_a_pas_de_libelle() {
        assertThat(new IdentiteEtudiant(null, null, null).libelle()).isNull();
        assertThat(new IdentiteEtudiant(" ", "", "").libelle()).isNull();
    }

    @Test
    void l_identite_n_apparait_jamais_dans_un_log() {
        assertThat(new IdentiteEtudiant("Camille", "Roux", "croux").toString())
                .doesNotContain("Camille", "Roux", "croux");
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Objets de valeur de l'UC15 : identifiant de l'IUT et identité d'un participant. */
class IdentiteParticipantTest {

    private static final IdentifiantIut IDENTIFIANT = IdentifiantIut.de("adupont");

    @Test
    void l_identifiant_est_nettoye_et_mis_en_minuscules() {
        assertThat(IdentifiantIut.de("  ADupont ")).isEqualTo(IDENTIFIANT);
        assertThat(IdentifiantIut.de("a.dupont-2_b").valeur()).isEqualTo("a.dupont-2_b");
        assertThat(IdentifiantIut.de("a".repeat(64)).valeur()).hasSize(64);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "*", "a dupont", "adupont)(uid=*", "adupont\\2a", "a\u0000b", "élève",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void un_identifiant_mal_forme_est_refuse(String texte) {
        assertThatThrownBy(() -> IdentifiantIut.de(texte)).isInstanceOf(IdentiteInvalideException.class)
                .hasMessage("Vérifie ton identifiant.");
    }

    @Test
    void une_identite_declaree_est_nettoyee_et_non_verifiee() {
        IdentiteParticipant identite = IdentiteParticipant.declaree(IDENTIFIANT, " Dupont ", " ");

        assertThat(identite.nom()).isEqualTo("Dupont");
        assertThat(identite.prenom()).isNull();
        assertThat(identite.verifiee()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "Du\npont", "Du\u0000pont"})
    void un_nom_vide_ou_avec_un_caractere_de_controle_est_refuse(String nom) {
        assertThatThrownBy(() -> IdentiteParticipant.declaree(IDENTIFIANT, nom, null))
                .isInstanceOf(IdentiteInvalideException.class);
    }

    @Test
    void un_nom_ou_un_prenom_de_plus_de_100_caracteres_est_refuse_s_il_est_declare_et_coupe_s_il_vient_de_l_annuaire() {
        String long101 = "a".repeat(101);

        assertThatThrownBy(() -> IdentiteParticipant.declaree(IDENTIFIANT, long101, null))
                .isInstanceOf(IdentiteInvalideException.class);
        assertThatThrownBy(() -> IdentiteParticipant.declaree(IDENTIFIANT, "Dupont", long101))
                .isInstanceOf(IdentiteInvalideException.class);
        IdentiteParticipant verifiee = IdentiteParticipant.verifiee(IDENTIFIANT, long101, null);
        assertThat(verifiee.nom()).hasSize(100);
        assertThat(verifiee.verifiee()).isTrue();
    }

    @Test
    void ni_l_identifiant_ni_le_nom_n_apparaissent_dans_tostring() {
        assertThat(IDENTIFIANT.toString()).doesNotContain("adupont");
        assertThat(IdentiteParticipant.declaree(IDENTIFIANT, "Dupont", "Alice").toString())
                .doesNotContain("adupont").doesNotContain("Dupont").doesNotContain("Alice");
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PseudonymeTest {

    @Test
    void les_espaces_de_debut_et_de_fin_sont_retires() {
        assertThat(Pseudonyme.de("  Alice  ").valeur()).isEqualTo("Alice");
    }

    @Test
    void une_espace_insecable_ou_une_tabulation_au_bord_est_retiree() {
        assertThat(Pseudonyme.de(" \tAlice ").valeur()).isEqualTo("Alice");
    }

    @Test
    void le_texte_est_normalise_en_nfc() {
        String decompose = "Zoé";
        String compose = "Zoé";

        assertThat(Pseudonyme.de(decompose).valeur()).isEqualTo(compose);
    }

    @Test
    void la_casse_est_conservee() {
        assertThat(Pseudonyme.de("AliCe").valeur()).isEqualTo("AliCe");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Alice", "Zoé", "Léa2", "R2D2", "2Pac", "Ünal", "Çağla", "Ольга", "李雷"})
    void les_lettres_accentuees_ou_non_et_les_chiffres_sont_acceptes(String texte) {
        assertThat(Pseudonyme.de(texte).valeur()).isEqualTo(texte);
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "42", "Le petit", "Jean-Paul", "Jean Pierre", "Al_ice", "Alice!", "O'Neil",
            "Al.ice", "😀😀", "Alice😀"})
    void un_pseudonyme_sans_lettre_ou_avec_une_espace_ou_un_caractere_special_est_refuse(String texte) {
        assertThatThrownBy(() -> Pseudonyme.de(texte)).isInstanceOf(PseudonymeInvalideException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "A", " A ", "  "})
    void un_pseudonyme_absent_vide_ou_trop_court_est_refuse(String texte) {
        assertThatThrownBy(() -> Pseudonyme.de(texte)).isInstanceOf(PseudonymeInvalideException.class);
    }

    @Test
    void un_pseudonyme_de_21_caracteres_est_refuse() {
        assertThatThrownBy(() -> Pseudonyme.de("A".repeat(21))).isInstanceOf(PseudonymeInvalideException.class);
    }

    @Test
    void les_bornes_2_et_20_caracteres_sont_acceptees() {
        assertThat(Pseudonyme.de("Al").valeur()).hasSize(2);
        assertThat(Pseudonyme.de("A".repeat(20)).valeur()).hasSize(20);
    }

    @Test
    void la_longueur_compte_des_caracteres_unicode_et_non_des_unites_utf16() {
        // « 𝐀 » (U+1D400) est une lettre hors du plan de base : 2 unités UTF-16, 1 caractère.
        String vingtLettres = "𝐀".repeat(20);

        assertThat(Pseudonyme.de(vingtLettres).valeur()).isEqualTo(vingtLettres);
        assertThatThrownBy(() -> Pseudonyme.de(vingtLettres + "𝐀"))
                .isInstanceOf(PseudonymeInvalideException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Al\tice", "Al\nice", "Al\u0000ice", "Al\u007Fice", "Al\u0085ice"})
    void un_caractere_de_controle_est_refuse(String texte) {
        assertThatThrownBy(() -> Pseudonyme.de(texte)).isInstanceOf(PseudonymeInvalideException.class);
    }

    @Test
    void le_message_de_refus_ne_recopie_pas_le_pseudonyme() {
        assertThatThrownBy(() -> Pseudonyme.de("Le petit"))
                .hasMessage("Ton pseudonyme doit faire de 2 à 20 lettres ou chiffres, sans espace ni caractère spécial.")
                .satisfies(e -> assertThat(((PseudonymeInvalideException) e).champ()).isEqualTo("pseudonyme"));
    }

    @Test
    void un_pseudonyme_non_nettoye_ne_peut_pas_etre_construit_directement() {
        assertThatThrownBy(() -> new Pseudonyme(" Alice")).isInstanceOf(PseudonymeInvalideException.class);
        assertThatThrownBy(() -> new Pseudonyme("Zoé")).isInstanceOf(PseudonymeInvalideException.class);
        assertThatThrownBy(() -> new Pseudonyme(null)).isInstanceOf(PseudonymeInvalideException.class);
    }

    @Test
    void alice_et_alice_en_minuscules_sont_deux_pseudonymes_differents() {
        assertThat(Pseudonyme.de("Alice")).isNotEqualTo(Pseudonyme.de("alice"));
    }

    @Test
    void la_proposition_ajoute_2_a_la_fin() {
        assertThat(Pseudonyme.de("Alice").proposerAlternative(Set.of("Alice")).valeur()).isEqualTo("Alice2");
    }

    @Test
    void la_proposition_saute_les_pseudonymes_deja_pris() {
        Set<String> pris = Set.of("Alice", "Alice2", "Alice3");

        assertThat(Pseudonyme.de("Alice").proposerAlternative(pris).valeur()).isEqualTo("Alice4");
    }

    @Test
    void la_proposition_raccourcit_la_racine_pour_rester_a_20_caracteres() {
        Pseudonyme vingt = Pseudonyme.de("ABCDEFGHIJKLMNOPQRST");

        assertThat(vingt.proposerAlternative(Set.of(vingt.valeur())).valeur()).isEqualTo("ABCDEFGHIJKLMNOPQRS2");
        assertThat(vingt.proposerAlternative(Set.of(vingt.valeur(), "ABCDEFGHIJKLMNOPQRS2")).valeur())
                .isEqualTo("ABCDEFGHIJKLMNOPQRS3");
    }

    @Test
    void la_proposition_reste_a_20_caracteres_avec_un_suffixe_a_deux_chiffres() {
        Pseudonyme vingt = Pseudonyme.de("ABCDEFGHIJKLMNOPQRST");
        Set<String> pris = Set.of(vingt.valeur(), "ABCDEFGHIJKLMNOPQRS2", "ABCDEFGHIJKLMNOPQRS3",
                "ABCDEFGHIJKLMNOPQRS4", "ABCDEFGHIJKLMNOPQRS5", "ABCDEFGHIJKLMNOPQRS6", "ABCDEFGHIJKLMNOPQRS7",
                "ABCDEFGHIJKLMNOPQRS8", "ABCDEFGHIJKLMNOPQRS9");

        assertThat(vingt.proposerAlternative(pris).valeur()).isEqualTo("ABCDEFGHIJKLMNOPQR10");
    }

    @Test
    void la_proposition_garde_une_lettre_quand_la_seule_lettre_est_en_dernier() {
        // Raccourcie à 19 par le début, la racine ne garderait que des chiffres : elle est prise à la fin.
        Pseudonyme pseudo = Pseudonyme.de("1234567890123456789A");

        assertThat(pseudo.proposerAlternative(Set.of(pseudo.valeur())).valeur()).isEqualTo("234567890123456789A2");
    }

    @Test
    void un_pseudonyme_laisse_vide_recoit_le_premier_nom_joueur_libre() {
        assertThat(Pseudonyme.facultatif(null)).isNull();
        assertThat(Pseudonyme.facultatif(" \t ")).isNull();
        assertThat(Pseudonyme.facultatif(" Alice ")).isEqualTo(Pseudonyme.de("Alice"));

        assertThat(Pseudonyme.attribuer(Set.of()).valeur()).isEqualTo("Joueur1");
        assertThat(Pseudonyme.attribuer(Set.of("Joueur1", "Joueur3", "Alice")).valeur()).isEqualTo("Joueur2");
    }

    @Test
    void le_pseudonyme_ne_apparait_pas_dans_tostring() {
        assertThat(Pseudonyme.de("Alice").toString()).doesNotContain("Alice");
    }
}

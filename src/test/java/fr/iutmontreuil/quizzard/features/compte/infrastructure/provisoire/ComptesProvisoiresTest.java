package fr.iutmontreuil.quizzard.features.compte.infrastructure.provisoire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;
import fr.iutmontreuil.quizzard.features.compte.application.port.EnseignantRepository;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import fr.iutmontreuil.quizzard.features.compte.domain.RoleCompte;
import fr.iutmontreuil.quizzard.features.compte.infrastructure.provisoire.ComptesProvisoires.Compte;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ComptesProvisoiresTest {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EnseignantRepository enseignants;

    @BeforeEach
    void aucun_compte() {
        jdbc.sql("DELETE FROM enseignant WHERE identifiant_ldap LIKE 'provisoire.%'").update();
    }

    private ComptesProvisoires demarrerAvec(String comptes) {
        ComptesProvisoires provisoires = new ComptesProvisoires(jdbc, enseignants, Clock.systemDefaultZone(), comptes);
        provisoires.enregistrer();
        return provisoires;
    }

    private Object empreinte(String identifiant) {
        return jdbc.sql("SELECT mot_de_passe_hash FROM enseignant WHERE identifiant_ldap = :i")
                .param("i", identifiant).query().singleRow().get("mot_de_passe_hash");
    }

    @Test
    void la_liste_est_lue_avec_un_separateur_possible_dans_le_mot_de_passe() {
        assertThat(ComptesProvisoires.lire(" Provisoire.Un |ENSEIGNANT| Ada | Lovelace |mot|de|passe ;"
                + "provisoire.admin|ADMINISTRATEUR|Alan|Turing|autre;"))
                .containsExactly(
                        new Compte("provisoire.un", RoleCompte.ENSEIGNANT, "Ada", "Lovelace", "mot|de|passe"),
                        new Compte("provisoire.admin", RoleCompte.ADMINISTRATEUR, "Alan", "Turing", "autre"));
        assertThat(ComptesProvisoires.lire("")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"a|ENSEIGNANT|Ada|Lovelace", "a|ETUDIANT|Ada|Lovelace|secret", "a|ENSEIGNANT||Lovelace|secret",
            "|ENSEIGNANT|Ada|Lovelace|secret"})
    void un_compte_mal_ecrit_arrete_le_demarrage_sans_montrer_le_mot_de_passe(String compte) {
        assertThatThrownBy(() -> ComptesProvisoires.lire("ok|ENSEIGNANT|Ada|Lovelace|secret;" + compte))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("compte n° 2")
                .hasMessageNotContaining("secret");
    }

    @Test
    void seule_l_empreinte_bcrypt_est_enregistree_et_le_bon_mot_de_passe_ouvre_le_compte() {
        ComptesProvisoires provisoires = demarrerAvec("provisoire.un|ENSEIGNANT|Ada|Lovelace|secret");

        assertThat((String) empreinte("provisoire.un")).startsWith("$2a$").doesNotContain("secret");
        assertThat(provisoires.authentifier("provisoire.un", "secret")).hasValueSatisfying(compte ->
                assertThat(compte).usingRecursiveComparison().ignoringFields("idEnseignant")
                        .isEqualTo(new Enseignant(null, "provisoire.un", "Lovelace", "Ada", RoleCompte.ENSEIGNANT)));
        assertThat(provisoires.authentifier("provisoire.un", "Secret")).isEmpty();
        assertThat(provisoires.authentifier("provisoire.inconnu", "secret")).isEmpty();
        assertThat(provisoires.authentifier("provisoire.inconnu", "compte inexistant")).isEmpty();
    }

    @Test
    void un_redemarrage_met_le_compte_a_jour_et_coupe_celui_qui_est_retire() {
        demarrerAvec("provisoire.un|ENSEIGNANT|Ada|Lovelace|secret;provisoire.deux|ENSEIGNANT|Alan|Turing|secret");
        Long id = enseignants.trouverParIdentifiant("provisoire.un").orElseThrow().idEnseignant();

        ComptesProvisoires provisoires = demarrerAvec("provisoire.un|ADMINISTRATEUR|Ada|King|nouveau");

        assertThat(provisoires.authentifier("provisoire.un", "nouveau"))
                .contains(new Enseignant(id, "provisoire.un", "King", "Ada", RoleCompte.ADMINISTRATEUR));
        assertThat(provisoires.authentifier("provisoire.un", "secret")).isEmpty();
        assertThat(provisoires.authentifier("provisoire.deux", "secret")).isEmpty();
        // Le compte retiré garde sa ligne : ses cours y sont rattachés.
        assertThat(enseignants.trouverParIdentifiant("provisoire.deux")).isPresent();
    }

    @Test
    void un_compte_venu_de_l_annuaire_n_est_jamais_modifie() {
        jdbc.sql("""
                INSERT INTO enseignant (identifiant_ldap, nom, prenom, origine_compte, role, date_creation)
                VALUES ('provisoire.ldap', 'Hopper', 'Grace', 'LDAP', 'ENSEIGNANT', LOCALTIMESTAMP)
                """).update();

        ComptesProvisoires provisoires = demarrerAvec("provisoire.ldap|ADMINISTRATEUR|Faux|Compte|secret");

        assertThat(empreinte("provisoire.ldap")).isNull();
        assertThat(provisoires.authentifier("provisoire.ldap", "secret")).isEmpty();
        assertThat(enseignants.trouverParIdentifiant("provisoire.ldap").orElseThrow().nom()).isEqualTo("Hopper");
    }
}

package fr.iutmontreuil.quizzard.features.compte.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.compte.application.port.LimiteurTentatives;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import fr.iutmontreuil.quizzard.features.compte.domain.IdentifiantsInvalidesException;
import fr.iutmontreuil.quizzard.features.compte.domain.RoleCompte;
import fr.iutmontreuil.quizzard.features.compte.domain.TentativesDepasseesException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

class SeConnecterUseCaseTest {

    private static final Enseignant PROF = new Enseignant(7L, "prof.test", "Nom", "Prénom", RoleCompte.ENSEIGNANT);

    /** Tout ce que le cas d'usage déclenche, dans l'ordre. */
    private final List<String> appels = new ArrayList<>();
    private boolean bloque;

    private final SeConnecterUseCase useCase = new SeConnecterUseCase(
            (identifiant, motDePasse) -> {
                appels.add("annuaire " + identifiant);
                return identifiant.equals("prof.test") && motDePasse.equals(" Secret ")
                        ? Optional.of(PROF) : Optional.empty();
            },
            new LimiteurTentatives() {
                @Override
                public void tenter(String identifiant) {
                    appels.add("tenter " + identifiant);
                    if (bloque) {
                        throw new TentativesDepasseesException();
                    }
                }

                @Override
                public void reussite(String identifiant) {
                    appels.add("reussite " + identifiant);
                }
            },
            enseignant -> appels.add("session " + enseignant.idEnseignant()),
            new JournalEvenements() {
                @Override
                public void evenement(String nom, Map<String, Object> champs) {
                    appels.add(nom + champs);
                }

                @Override
                public void regleRefusee(String nom, Map<String, Object> champs) {
                    appels.add(nom + champs);
                }

                @Override
                public void actionSensible(String nom, Map<String, Object> champs) {
                    appels.add(nom + champs);
                }
            });

    @Test
    void une_connexion_reussie_ouvre_la_session_puis_la_journalise() {
        assertThat(useCase.executer("prof.test", " Secret ")).isEqualTo(PROF);

        assertThat(appels).containsExactly("tenter prof.test", "annuaire prof.test", "reussite prof.test",
                "session 7", "connexion{cible=7}");
    }

    @Test
    void la_casse_et_les_espaces_de_l_identifiant_ne_changent_pas_le_compte() {
        useCase.executer("  Prof.TEST ", " Secret ");

        assertThat(appels).startsWith("tenter prof.test", "annuaire prof.test");
    }

    @Test
    void un_echec_n_ouvre_pas_de_session_et_ne_journalise_pas_l_identifiant() {
        assertThatThrownBy(() -> useCase.executer("prof.test", "faux"))
                .isInstanceOf(IdentifiantsInvalidesException.class);

        assertThat(appels).containsExactly("tenter prof.test", "annuaire prof.test", "connexion_refusee{}");
    }

    @Test
    void un_identifiant_bloque_n_est_pas_verifie_meme_avec_le_bon_mot_de_passe() {
        bloque = true;

        assertThatThrownBy(() -> useCase.executer("prof.test", " Secret "))
                .isInstanceOf(TentativesDepasseesException.class);

        assertThat(appels).containsExactly("tenter prof.test", "connexion_bloquee{}");
    }
}

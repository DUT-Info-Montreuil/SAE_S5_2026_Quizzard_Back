package fr.iutmontreuil.quizzard.features.seance.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDeTentativesException;

class MemoireLimiteurTentativesTest {

    private static final Long SEANCE = 5L;
    private static final IdentifiantIut ALICE = IdentifiantIut.de("adupont");

    private Instant maintenant = Instant.parse("2027-01-04T08:00:00Z");

    private final MemoireLimiteurTentatives limiteur = new MemoireLimiteurTentatives(5, Duration.ofMinutes(1),
            new Clock() {
                @Override
                public Instant instant() {
                    return maintenant;
                }

                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return this;
                }
            });

    @Test
    void cinq_echecs_bloquent_cet_identifiant_dans_cette_seance_seulement() {
        echouer(5);

        assertThatThrownBy(() -> limiteur.verifier(SEANCE, ALICE)).isInstanceOf(TropDeTentativesException.class);
        assertThatCode(() -> limiteur.verifier(SEANCE, IdentifiantIut.de("bmartin"))).doesNotThrowAnyException();
        assertThatCode(() -> limiteur.verifier(6L, ALICE)).doesNotThrowAnyException();
    }

    @Test
    void le_blocage_dure_une_minute_apres_le_dernier_echec_et_un_essai_refuse_ne_le_prolonge_pas() {
        echouer(4);
        limiteur.verifier(SEANCE, ALICE);
        avancer(4);
        limiteur.echec(SEANCE, ALICE);

        avancer(59);
        assertThatThrownBy(() -> limiteur.verifier(SEANCE, ALICE)).isInstanceOf(TropDeTentativesException.class);
        avancer(1);
        assertThatCode(() -> limiteur.verifier(SEANCE, ALICE)).doesNotThrowAnyException();
    }

    @Test
    void une_reussite_remet_le_compteur_a_zero() {
        echouer(4);
        limiteur.verifier(SEANCE, ALICE);
        limiteur.succes(SEANCE, ALICE);

        assertThatCode(() -> echouer(5)).doesNotThrowAnyException();
    }

    @Test
    void une_tentative_annulee_ne_compte_pas_et_n_efface_pas_les_echecs() {
        echouer(4);
        IntStream.range(0, 10).forEach(i -> {
            limiteur.verifier(SEANCE, ALICE);
            limiteur.annuler(SEANCE, ALICE);
        });

        echouer(1);
        assertThatThrownBy(() -> limiteur.verifier(SEANCE, ALICE)).isInstanceOf(TropDeTentativesException.class);
    }

    @Test
    void des_essais_simultanes_ne_depassent_pas_la_limite() {
        AtomicInteger acceptes = new AtomicInteger();
        IntStream.range(0, 200).parallel().forEach(i -> {
            try {
                limiteur.verifier(SEANCE, ALICE);
                acceptes.incrementAndGet();
            } catch (TropDeTentativesException e) {
                // Refusé : attendu au-delà de la limite.
            }
        });

        assertThat(acceptes).hasValue(5);
    }

    private void echouer(int fois) {
        IntStream.range(0, fois).forEach(i -> {
            limiteur.verifier(SEANCE, ALICE);
            limiteur.echec(SEANCE, ALICE);
        });
    }

    private void avancer(int secondes) {
        maintenant = maintenant.plusSeconds(secondes);
    }
}

package fr.iutmontreuil.quizzard.features.compte.infrastructure.securite;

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

import fr.iutmontreuil.quizzard.features.compte.domain.TentativesDepasseesException;

class MemoireLimiteurTentativesTest {

    private Instant maintenant = Instant.parse("2027-01-04T08:00:00Z");

    private final MemoireLimiteurTentatives limiteur = new MemoireLimiteurTentatives(new Clock() {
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
    void le_sixieme_essai_apres_cinq_echecs_est_bloque() {
        echouer("prof", 5);

        assertThatThrownBy(() -> limiteur.tenter("prof")).isInstanceOf(TentativesDepasseesException.class);
        assertThatCode(() -> limiteur.tenter("autre")).doesNotThrowAnyException();
    }

    @Test
    void le_blocage_dure_quinze_minutes_et_un_essai_refuse_ne_le_prolonge_pas() {
        echouer("prof", 5);

        avancer(Duration.ofMinutes(14));
        assertThatThrownBy(() -> limiteur.tenter("prof")).isInstanceOf(TentativesDepasseesException.class);
        avancer(Duration.ofMinutes(1));
        assertThatCode(() -> limiteur.tenter("prof")).doesNotThrowAnyException();
    }

    @Test
    void une_reussite_remet_le_compteur_a_zero() {
        echouer("prof", 4);
        limiteur.tenter("prof");
        limiteur.reussite("prof");

        assertThatCode(() -> echouer("prof", 5)).doesNotThrowAnyException();
    }

    @Test
    void des_essais_simultanes_ne_depassent_pas_la_limite() {
        AtomicInteger acceptes = new AtomicInteger();
        IntStream.range(0, 200).parallel().forEach(i -> {
            try {
                limiteur.tenter("prof");
                acceptes.incrementAndGet();
            } catch (TentativesDepasseesException e) {
                // Refusé : attendu au-delà de la limite.
            }
        });

        assertThat(acceptes).hasValue(5);
    }

    private void echouer(String identifiant, int fois) {
        IntStream.range(0, fois).forEach(i -> limiteur.tenter(identifiant));
    }

    private void avancer(Duration duree) {
        maintenant = maintenant.plus(duree);
    }
}

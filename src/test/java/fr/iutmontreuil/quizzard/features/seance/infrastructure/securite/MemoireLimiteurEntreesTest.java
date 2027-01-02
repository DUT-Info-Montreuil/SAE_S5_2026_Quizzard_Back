package fr.iutmontreuil.quizzard.features.seance.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

import fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException;

class MemoireLimiteurEntreesTest {

    private static final Long SEANCE = 5L;
    private static final UUID APPAREIL = UUID.randomUUID();

    private Instant maintenant = Instant.parse("2027-01-04T08:00:00Z");

    private final MemoireLimiteurEntrees limiteur = new MemoireLimiteurEntrees(3, new Clock() {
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

    @AfterEach
    void fermer() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void trois_entrees_bloquent_cet_appareil_dans_cette_seance_seulement() {
        entrer(3);

        refuse();
        assertThatCode(() -> limiteur.compter(SEANCE, UUID.randomUUID())).doesNotThrowAnyException();
        assertThatCode(() -> limiteur.compter(6L, APPAREIL)).doesNotThrowAnyException();
    }

    @Test
    void une_transaction_annulee_ne_compte_pas() {
        entrer(2);
        IntStream.range(0, 5).forEach(i -> entrerPuisTerminer(TransactionSynchronization.STATUS_ROLLED_BACK));

        entrerPuisTerminer(TransactionSynchronization.STATUS_COMMITTED);

        refuse();
    }

    @Test
    void l_appareil_est_oublie_un_jour_apres_sa_derniere_entree() {
        entrer(3);

        maintenant = maintenant.plus(Duration.ofHours(24)).minusSeconds(1);
        refuse();
        maintenant = maintenant.plusSeconds(1);
        assertThatCode(() -> entrer(3)).doesNotThrowAnyException();
    }

    @Test
    void des_entrees_simultanees_ne_depassent_pas_la_limite() {
        AtomicInteger acceptees = new AtomicInteger();
        IntStream.range(0, 200).parallel().forEach(i -> {
            try {
                limiteur.compter(SEANCE, APPAREIL);
                acceptees.incrementAndGet();
            } catch (TropDEntreesException e) {
                // Refusée : attendu au-delà de la limite.
            }
        });

        assertThat(acceptees).hasValue(3);
    }

    private void entrer(int fois) {
        IntStream.range(0, fois).forEach(i -> limiteur.compter(SEANCE, APPAREIL));
    }

    private void entrerPuisTerminer(int statut) {
        TransactionSynchronizationManager.initSynchronization();
        limiteur.compter(SEANCE, APPAREIL);
        TransactionSynchronizationUtils.triggerAfterCompletion(statut);
        TransactionSynchronizationManager.clearSynchronization();
    }

    private void refuse() {
        assertThatThrownBy(() -> limiteur.compter(SEANCE, APPAREIL)).isInstanceOf(TropDEntreesException.class);
    }
}

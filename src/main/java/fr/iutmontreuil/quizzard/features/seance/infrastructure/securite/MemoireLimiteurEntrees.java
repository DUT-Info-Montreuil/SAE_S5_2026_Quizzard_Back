package fr.iutmontreuil.quizzard.features.seance.infrastructure.securite;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import fr.iutmontreuil.quizzard.features.seance.application.port.LimiteurEntrees;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException;

/**
 * Compteurs d'entrées par séance et par appareil. L'entrée est comptée tout de suite, pour que des requêtes simultanées
 * ne dépassent pas la limite, puis retirée si la transaction est annulée.
 */
// shortcut: compteurs en mémoire, perdus au redémarrage ; à mettre en base si le back passe à plusieurs instances.
@Component
class MemoireLimiteurEntrees implements LimiteurEntrees {

    private record Cle(Long idSession, UUID appareil) {
    }

    private record Entrees(int nombre, Instant fin) {
    }

    private final Map<Cle, Entrees> entrees = new ConcurrentHashMap<>();
    private final int entreesMax;
    private final Clock horloge;

    MemoireLimiteurEntrees(@Value("${quizzard.entrees-appareil.max}") int entreesMax, Clock horloge) {
        this.entreesMax = entreesMax;
        this.horloge = horloge;
    }

    @Override
    public void compter(Long idSession, UUID appareil) {
        Instant maintenant = horloge.instant();
        entrees.values().removeIf(e -> !e.fin().isAfter(maintenant));
        Cle cle = new Cle(idSession, appareil);
        entrees.compute(cle, (_, e) -> {
            int nombre = e == null ? 0 : e.nombre();
            if (nombre >= entreesMax) {
                throw new TropDEntreesException();
            }
            return new Entrees(nombre + 1, maintenant.plus(CONSERVATION));
        });
        retirerSiAnnulation(cle);
    }

    private void retirerSiAnnulation(Cle cle) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int statut) {
                if (statut == STATUS_ROLLED_BACK) {
                    entrees.computeIfPresent(cle,
                            (_, e) -> e.nombre() <= 1 ? null : new Entrees(e.nombre() - 1, e.fin()));
                }
            }
        });
    }
}

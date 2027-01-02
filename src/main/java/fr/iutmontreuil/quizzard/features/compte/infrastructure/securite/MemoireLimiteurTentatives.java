package fr.iutmontreuil.quizzard.features.compte.infrastructure.securite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.compte.application.port.LimiteurTentatives;
import fr.iutmontreuil.quizzard.features.compte.domain.TentativesDepasseesException;

/**
 * Cinq échecs successifs bloquent un identifiant 15 minutes après le dernier (dossier UC1, point V2, à valider). Le
 * blocage vise aussi un identifiant inconnu : il ne révèle pas quels comptes existent.
 */
// shortcut: compteurs en mémoire, perdus au redémarrage ; à mettre en base si le back passe à plusieurs instances.
@Component
class MemoireLimiteurTentatives implements LimiteurTentatives {

    static final int ECHECS_MAX = 5;
    static final Duration BLOCAGE = Duration.ofMinutes(15);

    private record Echecs(int nombre, Instant fin) {
    }

    private final Map<String, Echecs> echecs = new ConcurrentHashMap<>();
    private final Clock horloge;

    MemoireLimiteurTentatives(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public void tenter(String identifiant) {
        Instant maintenant = horloge.instant();
        echecs.values().removeIf(e -> !e.fin().isAfter(maintenant));
        echecs.compute(identifiant, (cle, e) -> {
            int nombre = e == null ? 0 : e.nombre();
            if (nombre >= ECHECS_MAX) {
                throw new TentativesDepasseesException();
            }
            return new Echecs(nombre + 1, maintenant.plus(BLOCAGE));
        });
    }

    @Override
    public void reussite(String identifiant) {
        echecs.remove(identifiant);
    }
}

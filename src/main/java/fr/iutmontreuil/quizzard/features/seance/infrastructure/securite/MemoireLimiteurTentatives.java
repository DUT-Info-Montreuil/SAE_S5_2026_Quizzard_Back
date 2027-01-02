package fr.iutmontreuil.quizzard.features.seance.infrastructure.securite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.seance.application.port.LimiteurTentatives;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDeTentativesException;

/**
 * Compteurs d'échecs par séance et par identifiant. Un compteur expire quand la durée du blocage est passée depuis la
 * dernière tentative. Le blocage est court : un étudiant peut le provoquer exprès pour gêner un camarade.
 */
// shortcut: compteurs en mémoire, perdus au redémarrage ; à mettre en base si le back passe à plusieurs instances.
// Nom de bean explicite : la feature compte a une classe du même nom.
@Component("memoireLimiteurTentativesSeance")
class MemoireLimiteurTentatives implements LimiteurTentatives {

    private record Cle(Long idSession, IdentifiantIut identifiant) {
    }

    private record Echecs(int nombre, Instant fin) {
    }

    private final Map<Cle, Echecs> echecs = new ConcurrentHashMap<>();
    private final int echecsMax;
    private final Duration blocage;
    private final Clock horloge;

    MemoireLimiteurTentatives(@Value("${quizzard.connexion-etudiant.echecs-max}") int echecsMax,
                              @Value("${quizzard.connexion-etudiant.blocage}") Duration blocage, Clock horloge) {
        this.echecsMax = echecsMax;
        this.blocage = blocage;
        this.horloge = horloge;
    }

    @Override
    public void verifier(Long idSession, IdentifiantIut identifiant) {
        Instant maintenant = horloge.instant();
        echecs.values().removeIf(e -> !e.fin().isAfter(maintenant));
        echecs.compute(new Cle(idSession, identifiant), (cle, e) -> {
            int nombre = e == null ? 0 : e.nombre();
            if (nombre >= echecsMax) {
                throw new TropDeTentativesException();
            }
            return new Echecs(nombre + 1, maintenant.plus(blocage));
        });
    }

    @Override
    public void echec(Long idSession, IdentifiantIut identifiant) {
        echecs.computeIfPresent(new Cle(idSession, identifiant),
                (cle, e) -> new Echecs(e.nombre(), horloge.instant().plus(blocage)));
    }

    @Override
    public void succes(Long idSession, IdentifiantIut identifiant) {
        echecs.remove(new Cle(idSession, identifiant));
    }

    @Override
    public void annuler(Long idSession, IdentifiantIut identifiant) {
        echecs.computeIfPresent(new Cle(idSession, identifiant),
                (cle, e) -> e.nombre() <= 1 ? null : new Echecs(e.nombre() - 1, e.fin()));
    }
}

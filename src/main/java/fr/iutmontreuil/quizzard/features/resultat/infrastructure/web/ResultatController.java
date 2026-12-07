package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.time.Clock;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.resultat.application.ConsulterResultatsSeanceUseCase;
import fr.iutmontreuil.quizzard.features.resultat.application.ListerSeancesDuCoursUseCase;

/**
 * UC17 « Consulter les résultats d'une séance » (écran E10, ouvert par le bouton « Résultats » d'un cours sur E2).
 * Deux lectures réservées à l'enseignant propriétaire, lu dans la session de connexion par les cas d'usage. Rien
 * n'est écrit ni journalisé. Les résultats contiennent des pseudonymes et, pour un quiz noté, des identités : jamais
 * en cache.
 */
@RestController
class ResultatController {

    private final ListerSeancesDuCoursUseCase listerSeances;
    private final ConsulterResultatsSeanceUseCase consulterResultats;
    private final Clock horloge;

    ResultatController(ListerSeancesDuCoursUseCase listerSeances, ConsulterResultatsSeanceUseCase consulterResultats,
                       Clock horloge) {
        this.listerSeances = listerSeances;
        this.consulterResultats = consulterResultats;
        this.horloge = horloge;
    }

    @GetMapping("/api/cours/{idCours}/sessions")
    ResponseEntity<List<SeanceResumeeResponse>> listerSeances(@PathVariable Long idCours) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(listerSeances.executer(idCours).stream()
                        .map(s -> SeanceResumeeResponse.de(s, horloge.getZone()))
                        .toList());
    }

    @GetMapping("/api/sessions/{idSession}/resultats")
    ResponseEntity<ResultatsSeanceResponse> consulter(@PathVariable Long idSession) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ResultatsSeanceResponse.de(consulterResultats.executer(idSession), horloge.getZone()));
    }
}

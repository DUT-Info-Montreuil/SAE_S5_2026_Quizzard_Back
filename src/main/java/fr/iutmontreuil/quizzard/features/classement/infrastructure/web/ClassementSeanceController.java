package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.classement.application.ConsulterClassementSeanceUseCase;

/**
 * Classement projeté d'une séance (E6, UC11 et UC12). Réservé à l'enseignant propriétaire de la séance, lu dans la
 * session de connexion. La réponse contient des pseudonymes : jamais en cache.
 */
@RestController
class ClassementSeanceController {

    private final ConsulterClassementSeanceUseCase consulterClassement;

    ClassementSeanceController(ConsulterClassementSeanceUseCase consulterClassement) {
        this.consulterClassement = consulterClassement;
    }

    @GetMapping("/api/sessions/{idSession}/classement")
    ResponseEntity<ClassementSeanceResponse> consulter(@PathVariable Long idSession) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ClassementSeanceResponse.de(consulterClassement.executer(idSession)));
    }
}

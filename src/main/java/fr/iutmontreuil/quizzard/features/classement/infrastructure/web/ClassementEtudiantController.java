package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.classement.application.ConsulterMonRangUseCase;

/**
 * UC12 « Consulter le classement », rang de l'étudiant (écran E9). Route publique : le participant est désigné par
 * l'en-tête {@code X-Jeton-Participant}, jamais par un identifiant lu dans la requête. Un en-tête absent donne
 * 401 {@code JETON_INVALIDE} (vérifié par le cas d'usage), pas 400.
 */
@RestController
class ClassementEtudiantController {

    static final String EN_TETE_JETON = "X-Jeton-Participant";

    private final ConsulterMonRangUseCase consulterMonRang;

    ClassementEtudiantController(ConsulterMonRangUseCase consulterMonRang) {
        this.consulterMonRang = consulterMonRang;
    }

    /** {@code 200} avec le rang de l'étudiant ({@code rang} nul avant la première clôture), jamais mis en cache. */
    @GetMapping("/api/public/sessions/{codeAcces}/classement/moi")
    ResponseEntity<MonRangResponse> monRang(@PathVariable String codeAcces,
                                            @RequestHeader(name = EN_TETE_JETON, required = false) String jeton) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(MonRangResponse.de(consulterMonRang.executer(codeAcces, jeton)));
    }
}

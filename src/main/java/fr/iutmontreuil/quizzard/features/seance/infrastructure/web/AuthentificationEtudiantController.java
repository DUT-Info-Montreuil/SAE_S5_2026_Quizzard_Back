package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.seance.application.AuthentifierEtudiantUseCase;
import fr.iutmontreuil.quizzard.features.seance.application.EntrerNonVerifieUseCase;
import fr.iutmontreuil.quizzard.features.seance.application.dto.AuthentifierEtudiantDto;
import fr.iutmontreuil.quizzard.features.seance.application.dto.EntrerNonVerifieDto;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ParticipantRejoint;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Routes publiques des étudiants pour entrer dans un quiz noté (UC15) : avec leur compte de l'IUT, ou par le formulaire
 * de secours quand l'annuaire ne répond pas. Même réponse que l'entrée sans compte : {@code 201} et un jeton secret,
 * jamais mis en cache, avec le cookie qui reconnaît l'appareil pour limiter ses entrées.
 */
@RestController
@RequestMapping("/api/public/sessions")
class AuthentificationEtudiantController {

    private final AuthentifierEtudiantUseCase authentifierEtudiant;
    private final EntrerNonVerifieUseCase entrerNonVerifie;

    AuthentificationEtudiantController(AuthentifierEtudiantUseCase authentifierEtudiant,
                                       EntrerNonVerifieUseCase entrerNonVerifie) {
        this.authentifierEtudiant = authentifierEtudiant;
        this.entrerNonVerifie = entrerNonVerifie;
    }

    /** Connexion avec le compte de l'IUT ; {@code 201} aussi quand l'étudiant reprend sa place. */
    @PostMapping("/{codeAcces}/participants/ldap")
    ResponseEntity<ParticipantRejointResponse> authentifier(@PathVariable String codeAcces,
                                                            @Valid @RequestBody AuthentifierEtudiantRequest requete,
                                                            @Parameter(hidden = true)
                                                            @CookieValue(name = CookieAppareil.NOM, required = false)
                                                            String cookie,
                                                            HttpServletRequest http) {
        UUID appareil = CookieAppareil.lire(cookie);
        return entre(authentifierEtudiant.executer(new AuthentifierEtudiantDto(codeAcces, requete.identifiant(),
                requete.motDePasse(), requete.pseudonyme(), appareil)), appareil, http);
    }

    /** Formulaire de secours : annuaire en panne et entrée non vérifiée autorisée par l'enseignant. */
    @PostMapping("/{codeAcces}/participants/non-verifie")
    ResponseEntity<ParticipantRejointResponse> entrerNonVerifie(@PathVariable String codeAcces,
                                                                @Valid @RequestBody EntrerNonVerifieRequest requete,
                                                                @Parameter(hidden = true)
                                                                @CookieValue(name = CookieAppareil.NOM, required = false)
                                                                String cookie,
                                                                HttpServletRequest http) {
        UUID appareil = CookieAppareil.lire(cookie);
        return entre(entrerNonVerifie.executer(new EntrerNonVerifieDto(codeAcces, requete.identifiant(),
                requete.nom(), requete.prenom(), requete.pseudonyme(), appareil)), appareil, http);
    }

    private static ResponseEntity<ParticipantRejointResponse> entre(ParticipantRejoint participant, UUID appareil,
                                                                    HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, CookieAppareil.ecrire(appareil, http.isSecure()))
                .body(SessionPubliqueMapper.versReponse(participant));
    }
}

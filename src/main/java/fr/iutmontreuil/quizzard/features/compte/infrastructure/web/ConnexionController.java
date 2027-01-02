package fr.iutmontreuil.quizzard.features.compte.infrastructure.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.compte.application.LireProfilUseCase;
import fr.iutmontreuil.quizzard.features.compte.application.SeConnecterUseCase;
import fr.iutmontreuil.quizzard.shared.application.port.CompteConnecte;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * UC1 « S'authentifier » (écran E1, « Se déconnecter » de E2 et E12). Le jeton CSRF et la connexion sont publics, le
 * profil et la déconnexion sont ouverts aux deux rôles ({@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/auth")
class ConnexionController {

    private final SeConnecterUseCase seConnecter;
    private final LireProfilUseCase lireProfil;
    private final CompteConnecte compteConnecte;

    ConnexionController(SeConnecterUseCase seConnecter, LireProfilUseCase lireProfil, CompteConnecte compteConnecte) {
        this.seConnecter = seConnecter;
        this.lireProfil = lireProfil;
        this.compteConnecte = compteConnecte;
    }

    /** Sans jeton quand le CSRF est coupé ({@code SECURITE_OUVERTE}) : 204, le front envoie alors ses requêtes sans. */
    @GetMapping("/csrf")
    ResponseEntity<JetonCsrfResponse> csrf(@Parameter(hidden = true) CsrfToken jeton) {
        return jeton == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(new JetonCsrfResponse(jeton.getToken()));
    }

    @PostMapping("/connexion")
    ResponseEntity<ProfilResponse> connecter(@Valid @RequestBody ConnexionRequete requete) {
        return ResponseEntity.ok(ProfilResponse.de(
                seConnecter.executer(requete.identifiant(), requete.motDePasse())));
    }

    @GetMapping("/moi")
    ResponseEntity<ProfilResponse> moi() {
        return ResponseEntity.ok(ProfilResponse.de(lireProfil.executer(compteConnecte.identifiant())));
    }

    @PostMapping("/deconnexion")
    ResponseEntity<Void> deconnecter(HttpServletRequest requete, HttpServletResponse reponse) {
        new SecurityContextLogoutHandler().logout(requete, reponse,
                SecurityContextHolder.getContext().getAuthentication());
        return ResponseEntity.noContent().build();
    }
}

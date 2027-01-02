package fr.iutmontreuil.quizzard.features.compte.infrastructure.securite;

import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.compte.application.port.SessionConnexion;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Session HTTP côté serveur, relue par la chaîne Spring Security à chaque requête. L'identifiant de session change à la
 * connexion (fixation de session), et le jeton CSRF avec lui.
 */
@Component
class SessionConnexionHttp implements SessionConnexion {

    private final HttpServletRequest requete;
    private final HttpServletResponse reponse;
    private final SessionAuthenticationStrategy renouvellement;
    private final SecurityContextRepository contextes = new HttpSessionSecurityContextRepository();

    /** La requête et la réponse reçues ici sont des mandataires de Spring : toujours celles de l'appel en cours. */
    SessionConnexionHttp(HttpServletRequest requete, HttpServletResponse reponse, CsrfTokenRepository jetonsCsrf) {
        this.requete = requete;
        this.reponse = reponse;
        this.renouvellement = new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(jetonsCsrf)));
    }

    @Override
    public void ouvrir(Enseignant enseignant) {
        Authentication connecte = UsernamePasswordAuthenticationToken.authenticated(enseignant.identifiant(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + enseignant.role())));
        renouvellement.onAuthentication(connecte, requete, reponse);
        SecurityContext contexte = SecurityContextHolder.createEmptyContext();
        contexte.setAuthentication(connecte);
        SecurityContextHolder.setContext(contexte);
        contextes.saveContext(contexte, requete, reponse);
    }
}

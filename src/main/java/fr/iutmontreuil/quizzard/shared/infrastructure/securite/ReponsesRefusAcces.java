package fr.iutmontreuil.quizzard.shared.infrastructure.securite;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.shared.infrastructure.journalisation.ChampsJournal;
import fr.iutmontreuil.quizzard.shared.infrastructure.web.ReponseErreur;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Réponses 401 et 403 décidées par la chaîne Spring Security, avant tout contrôleur : le gestionnaire
 * d'erreurs ne les voit pas, elles sont donc écrites ici, au même format ({@link ReponseErreur}).
 */
@Component
class ReponsesRefusAcces implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final RequestMatcher CONNEXION = PathPatternRequestMatcher.pathPattern(SecurityConfig.ROUTE_CONNEXION);

    private final JsonMapper json;
    private final AuthenticationTrustResolver confiance = new AuthenticationTrustResolverImpl();

    ReponsesRefusAcces(JsonMapper json) {
        this.json = json;
    }

    /** Pas connecté, ou session absente ou expirée. */
    @Override
    public void commence(HttpServletRequest requete, HttpServletResponse reponse, AuthenticationException e)
            throws IOException {
        ecrire(requete, reponse, e, HttpServletResponse.SC_UNAUTHORIZED, "Vous devez être connecté.");
    }

    /**
     * Connecté sans le droit, ou jeton CSRF absent. Le filtre CSRF passe avant le contrôle de connexion : une requête
     * sans session ni jeton CSRF arrive donc ici, et reçoit 401 comme toute requête sans session (QUIZZARD-74,
     * QUIZZARD-68). Sauf la connexion elle-même : son 401 veut dire « identifiants incorrects ». Un jeton CSRF périmé
     * y reçoit 403, et le front redemande un jeton puis rejoue la requête.
     */
    @Override
    public void handle(HttpServletRequest requete, HttpServletResponse reponse, AccessDeniedException e)
            throws IOException {
        if (!estConnecte() && !CONNEXION.matches(requete)) {
            ecrire(requete, reponse, e, HttpServletResponse.SC_UNAUTHORIZED, "Vous devez être connecté.");
            return;
        }
        ecrire(requete, reponse, e, HttpServletResponse.SC_FORBIDDEN, "Action non autorisée.");
    }

    private boolean estConnecte() {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        return connecte != null && connecte.isAuthenticated() && !confiance.isAnonymous(connecte);
    }

    private void ecrire(HttpServletRequest requete, HttpServletResponse reponse, Exception e, int statut,
                        String message) throws IOException {
        requete.setAttribute(ChampsJournal.ATTRIBUT_EXCEPTION, e.getClass().getSimpleName());
        reponse.setStatus(statut);
        reponse.setContentType(MediaType.APPLICATION_JSON_VALUE);
        reponse.setCharacterEncoding("UTF-8");
        reponse.getWriter().write(json.writeValueAsString(ReponseErreur.de(message)));
    }
}

package fr.iutmontreuil.quizzard.shared.infrastructure.securite;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.shared.application.port.CompteConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.domain.ExceptionAccesRefuse;
import fr.iutmontreuil.quizzard.shared.domain.ExceptionNonAuthentifie;

/**
 * Compte lu dans Spring Security : le nom de l'utilisateur connecté est son {@code identifiant_ldap}. La feature
 * {@code compte} (connexion, UC1) remplit ce contexte ; la plupart des tests le simulent ({@code @WithMockUser}).
 * <p>
 * Développement seulement : avec {@code SECURITE_OUVERTE=true}, un visiteur non connecté est pris pour
 * l'enseignant {@code quizzard.dev.identifiant-enseignant}, s'il est renseigné. À supprimer avec l'interrupteur.
 */
@Component
class EnseignantConnecteSecurite implements EnseignantConnecte, CompteConnecte {

    private final JdbcClient jdbc;
    private final boolean securiteOuverte;
    private final String identifiantDeDeveloppement;

    EnseignantConnecteSecurite(JdbcClient jdbc, @Value("${quizzard.securite.ouverte}") boolean securiteOuverte,
                               @Value("${quizzard.dev.identifiant-enseignant:}") String identifiantDeDeveloppement) {
        this.jdbc = jdbc;
        this.securiteOuverte = securiteOuverte;
        this.identifiantDeDeveloppement = identifiantDeDeveloppement;
    }

    static class EnseignantNonConnecteException extends ExceptionNonAuthentifie {
        EnseignantNonConnecteException() {
            super("Vous devez être connecté.");
        }
    }

    /** Compte connu mais sans le rôle enseignant (un administrateur) : 403, pas 404 (QUIZZARD-152). */
    static class RoleNonAutoriseException extends ExceptionAccesRefuse {
        RoleNonAutoriseException() {
            super("Action non autorisée.");
        }
    }

    private record CompteConnecte(Long idEnseignant, String role) {
    }

    /**
     * Le rôle est relu en base à chaque appel : il fait foi même si la session porte un rôle périmé, et il est aussi
     * vérifié avec {@code SECURITE_OUVERTE}, où la chaîne Spring Security laisse tout passer.
     */
    @Override
    public Long idEnseignant() {
        CompteConnecte compte = jdbc.sql("""
                        SELECT id_enseignant, role FROM enseignant WHERE identifiant_ldap = :identifiant
                        """)
                .param("identifiant", identifiant())
                .query(CompteConnecte.class)
                .optional()
                .orElseThrow(EnseignantNonConnecteException::new);
        if (!SecurityConfig.ROLE_ENSEIGNANT.equals(compte.role())) {
            throw new RoleNonAutoriseException();
        }
        return compte.idEnseignant();
    }

    @Override
    public String identifiant() {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        if (connecte != null && connecte.isAuthenticated() && !(connecte instanceof AnonymousAuthenticationToken)) {
            return connecte.getName();
        }
        if (securiteOuverte && !identifiantDeDeveloppement.isBlank()) {
            return identifiantDeDeveloppement;
        }
        throw new EnseignantNonConnecteException();
    }
}

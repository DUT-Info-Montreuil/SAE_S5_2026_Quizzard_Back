package fr.iutmontreuil.quizzard.features.compte.application.port;

import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;

/** Session de connexion du navigateur. */
public interface SessionConnexion {

    /** Ouvre la session de ce compte, avec un nouvel identifiant de session et un nouveau jeton CSRF. */
    void ouvrir(Enseignant enseignant);
}

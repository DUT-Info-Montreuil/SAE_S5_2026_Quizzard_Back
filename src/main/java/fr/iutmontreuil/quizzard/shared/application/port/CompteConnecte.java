package fr.iutmontreuil.quizzard.shared.application.port;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionNonAuthentifie;

/** Compte de la session de connexion, quel que soit son rôle ({@link EnseignantConnecte} exige le rôle enseignant). */
public interface CompteConnecte {

    /**
     * Identifiant de connexion ({@code enseignant.identifiant_ldap}).
     *
     * @throws ExceptionNonAuthentifie si personne n'est connecté (401)
     */
    String identifiant();
}

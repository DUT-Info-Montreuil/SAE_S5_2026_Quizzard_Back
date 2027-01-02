package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionNonAuthentifie;

/**
 * Identifiant inconnu, mot de passe faux ou compte sans rôle étudiant (401, UC15). Un seul message : il ne révèle ni
 * l'existence d'un compte ni la validité d'un mot de passe.
 */
public class IdentifiantsRefusesException extends ExceptionNonAuthentifie {

    public IdentifiantsRefusesException() {
        super("Connexion refusée : vérifie ton identifiant et ton mot de passe étudiant.");
    }

    @Override
    public String code() {
        return "IDENTIFIANTS_REFUSES";
    }
}

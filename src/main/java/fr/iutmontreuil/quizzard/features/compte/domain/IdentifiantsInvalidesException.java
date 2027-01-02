package fr.iutmontreuil.quizzard.features.compte.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionNonAuthentifie;

/**
 * Identifiant inconnu, mot de passe faux ou compte sans rôle : un seul message, qui ne dit ni quel champ est faux ni
 * si le compte existe (401).
 */
public class IdentifiantsInvalidesException extends ExceptionNonAuthentifie {

    public IdentifiantsInvalidesException() {
        super("Identifiant ou mot de passe incorrect. Vérifiez vos informations et réessayez.");
    }

    @Override
    public String code() {
        return "IDENTIFIANTS_INVALIDES";
    }
}

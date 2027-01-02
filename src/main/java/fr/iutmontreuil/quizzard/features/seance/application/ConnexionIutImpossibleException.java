package fr.iutmontreuil.quizzard.features.seance.application;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * L'annuaire ne répond pas pendant la connexion d'un étudiant (409, UC15). Le code dit au front quoi afficher :
 * {@code ENTREE_NON_VERIFIEE} ouvre le formulaire de secours, {@code ANNUAIRE_INDISPONIBLE} non.
 */
public class ConnexionIutImpossibleException extends ExceptionConflit {

    private final boolean entreeNonVerifieeAutorisee;

    public ConnexionIutImpossibleException(boolean entreeNonVerifieeAutorisee) {
        super("L'annuaire de l'IUT ne répond pas. " + (entreeNonVerifieeAutorisee
                ? "Entre avec ton nom et ton identifiant."
                : "Préviens ton enseignant."));
        this.entreeNonVerifieeAutorisee = entreeNonVerifieeAutorisee;
    }

    @Override
    public String code() {
        return entreeNonVerifieeAutorisee ? "ENTREE_NON_VERIFIEE" : "ANNUAIRE_INDISPONIBLE";
    }
}

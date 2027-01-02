package fr.iutmontreuil.quizzard.features.compte.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionNonAuthentifie;

/** La session désigne un compte qui n'existe plus : il faut se reconnecter (401). */
public class ProfilIntrouvableException extends ExceptionNonAuthentifie {

    public ProfilIntrouvableException() {
        super("Vous devez être connecté.");
    }
}

package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Pseudonyme absent, trop court ou trop long, contenant autre chose que des lettres et des chiffres, ou sans
 * aucune lettre (422). Dernier rempart derrière la validation du contrôleur. Le message ne recopie jamais le
 * pseudonyme reçu.
 */
public class PseudonymeInvalideException extends ExceptionDonneesInvalides {

    /** Message commun au contrôle de forme du contrôleur et au domaine, repris tel quel par le front. */
    public static final String MESSAGE =
            "Ton pseudonyme doit faire de 2 à 20 lettres ou chiffres, sans espace ni caractère spécial.";

    public PseudonymeInvalideException() {
        super("pseudonyme", MESSAGE);
    }
}

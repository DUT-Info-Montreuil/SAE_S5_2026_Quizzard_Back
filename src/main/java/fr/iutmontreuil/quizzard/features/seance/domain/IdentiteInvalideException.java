package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Identifiant, nom ou prénom mal formé à l'entrée d'un quiz noté : 422 {@code IDENTITE_INVALIDE}. Dernier rempart
 * derrière la validation du contrôleur ; la valeur reçue n'est jamais recopiée.
 */
public class IdentiteInvalideException extends ExceptionDonneesInvalides {

    private IdentiteInvalideException(String champ, String message) {
        super(champ, message);
    }

    public static IdentiteInvalideException identifiant() {
        return new IdentiteInvalideException("identifiant", "Vérifie ton identifiant.");
    }

    public static IdentiteInvalideException nom() {
        return new IdentiteInvalideException("nom", "Vérifie ton nom et ton prénom.");
    }

    @Override
    public String code() {
        return "IDENTITE_INVALIDE";
    }
}

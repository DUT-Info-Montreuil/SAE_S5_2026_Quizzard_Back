package fr.iutmontreuil.quizzard.features.seance.application.dto;

import java.util.UUID;

/**
 * Commande « se connecter à un quiz noté », valeurs telles que saisies ; {@code pseudonyme} est facultatif.
 * {@link #toString()} ne montre rien : ni le mot de passe, ni l'identifiant, ni le code d'accès ne vont dans un log.
 */
public record AuthentifierEtudiantDto(String codeAcces, String identifiant, String motDePasse, String pseudonyme,
                                      UUID appareil) {

    @Override
    public String toString() {
        return "AuthentifierEtudiantDto[masqué]";
    }
}

package fr.iutmontreuil.quizzard.features.seance.application.dto;

import java.util.UUID;

/**
 * Commande du formulaire de secours, valeurs telles que saisies ; {@code prenom} et {@code pseudonyme} sont
 * facultatifs. {@link #toString()} ne montre rien.
 */
public record EntrerNonVerifieDto(String codeAcces, String identifiant, String nom, String prenom,
                                  String pseudonyme, UUID appareil) {

    @Override
    public String toString() {
        return "EntrerNonVerifieDto[masqué]";
    }
}

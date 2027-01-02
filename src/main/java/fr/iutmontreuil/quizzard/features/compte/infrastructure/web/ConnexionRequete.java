package fr.iutmontreuil.quizzard.features.compte.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code POST /api/auth/connexion} (E1). */
record ConnexionRequete(
        @NotBlank(message = "L'identifiant est obligatoire.")
        @Size(max = 64, message = "L'identifiant est trop long.") String identifiant,
        @NotBlank(message = "Le mot de passe est obligatoire.")
        @Size(max = 128, message = "Le mot de passe est trop long.") String motDePasse) {

    /** Spring peut écrire le corps reçu dans les logs de débogage : ni l'identifiant ni le mot de passe n'y vont. */
    @Override
    public String toString() {
        return "ConnexionRequete[masquée]";
    }
}

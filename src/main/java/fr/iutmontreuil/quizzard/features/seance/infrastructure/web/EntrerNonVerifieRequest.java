package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeInvalideException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/public/sessions/{codeAcces}/participants/non-verifie} (formulaire de secours, sans mot de
 * passe). {@link #toString()} ne montre rien.
 */
record EntrerNonVerifieRequest(
        @NotBlank(message = "L'identifiant est obligatoire.")
        @Size(max = 64, message = "L'identifiant est trop long.") String identifiant,
        @NotBlank(message = "Le nom est obligatoire.")
        @Size(max = 100, message = "Le nom est trop long.") String nom,
        @Size(max = 100, message = "Le prénom est trop long.") String prenom,
        @Size(max = 20, message = PseudonymeInvalideException.MESSAGE)
        @Pattern(regexp = AuthentifierEtudiantRequest.MOTIF_PSEUDONYME_FACULTATIF,
                message = PseudonymeInvalideException.MESSAGE)
        String pseudonyme) {

    @Override
    public String toString() {
        return "EntrerNonVerifieRequest[masquée]";
    }
}

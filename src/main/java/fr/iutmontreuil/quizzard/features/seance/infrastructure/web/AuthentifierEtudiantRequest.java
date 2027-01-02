package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeInvalideException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/public/sessions/{codeAcces}/participants/ldap}. Le mot de passe est pris tel quel, espaces
 * comprises. Spring peut écrire le corps reçu dans les logs de débogage : {@link #toString()} ne montre rien.
 */
record AuthentifierEtudiantRequest(
        @NotBlank(message = "L'identifiant est obligatoire.")
        @Size(max = 64, message = "L'identifiant est trop long.") String identifiant,
        @NotEmpty(message = "Le mot de passe est obligatoire.")
        @Size(max = 128, message = "Le mot de passe est trop long.") String motDePasse,
        @Size(max = 20, message = PseudonymeInvalideException.MESSAGE)
        @Pattern(regexp = MOTIF_PSEUDONYME_FACULTATIF, message = PseudonymeInvalideException.MESSAGE)
        String pseudonyme) {

    /** Champ laissé vide, ou pseudonyme aux mêmes règles que l'entrée sans compte. */
    static final String MOTIF_PSEUDONYME_FACULTATIF =
            "[\\p{Zs}\\s]*+|" + RejoindreSessionRequest.MOTIF_PSEUDONYME;

    @Override
    public String toString() {
        return "AuthentifierEtudiantRequest[masquée]";
    }
}

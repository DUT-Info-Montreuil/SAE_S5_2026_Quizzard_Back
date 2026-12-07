package fr.iutmontreuil.quizzard.features.cours.infrastructure.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/cours/{idCours}/versions/{idVersion}/pages} (UC11). Un champ absent ou négatif, ou un
 * repère trop long, donne 400 REQUETE_INVALIDE.
 *
 * @param repereTexte texte de la page qui précède, extrait par PDF.js (300 caractères au plus)
 */
record InsererPageClassementRequete(
        @NotNull(message = "La page est obligatoire.")
        @PositiveOrZero(message = "La page doit être positive ou nulle.") Integer numeroPage,
        @NotNull(message = "Le rang est obligatoire.")
        @PositiveOrZero(message = "Le rang doit être positif ou nul.") Integer ordre,
        @NotNull(message = "Le classement est obligatoire.") Long idClassement,
        @Size(max = 300, message = "Le repère fait 300 caractères au plus.") String repereTexte) {
}

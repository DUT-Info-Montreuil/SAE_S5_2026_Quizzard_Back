package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import jakarta.validation.constraints.NotNull;

/** Corps de {@code POST /api/sessions/{idSession}/identites-non-verifiees} ; {@code false} retire l'autorisation. */
record AutoriserNonVerifiesRequete(
        @NotNull(message = "L'autorisation est obligatoire.") Boolean autorise) {
}

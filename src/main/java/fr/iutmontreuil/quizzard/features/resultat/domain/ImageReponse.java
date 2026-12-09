package fr.iutmontreuil.quizzard.features.resultat.domain;

/**
 * Image d'une proposition de QCM (ticket 145), pour que la répartition des résultats (UC17) la montre : l'enseignant
 * la lit sur {@code GET /api/images/{idImage}}.
 */
public record ImageReponse(Long idImage, int largeur, int hauteur) {
}

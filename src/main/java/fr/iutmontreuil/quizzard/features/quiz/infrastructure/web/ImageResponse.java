package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

/**
 * Image téléversée (UC4), pas encore rattachée à une question : son identifiant est ensuite envoyé avec le contenu
 * de la question.
 *
 * @param url route qui sert le fichier à l'enseignant, pour l'aperçu de E3
 */
record ImageResponse(Long idImage, String typeMime, long tailleOctets, int largeur, int hauteur, String url) {
}

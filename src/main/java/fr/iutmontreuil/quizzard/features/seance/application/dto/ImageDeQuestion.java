package fr.iutmontreuil.quizzard.features.seance.application.dto;

/**
 * Image de la question jouée (ticket 146), telle que la séance la lit : ses dimensions, pour réserver la place à
 * l'écran, et son fichier, rangé hors de l'espace public.
 *
 * @param cheminStockage chemin relatif dans le dossier de stockage ; jamais envoyé au client
 */
public record ImageDeQuestion(int largeur, int hauteur, String cheminStockage, String typeMime) {
}

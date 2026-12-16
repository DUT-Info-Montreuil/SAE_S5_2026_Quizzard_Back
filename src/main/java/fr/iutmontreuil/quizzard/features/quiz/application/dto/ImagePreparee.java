package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.nio.file.Path;

/**
 * Image contrôlée et éventuellement réduite (UC4), prête à être rangée.
 *
 * @param fichier   fichier à ranger : le fichier reçu, ou un fichier temporaire réduit
 * @param typeMime  {@code image/png}, {@code image/jpeg} ou {@code image/webp}
 * @param empreinte SHA-256 du fichier à ranger
 */
public record ImagePreparee(Path fichier, String typeMime, int largeur, int hauteur, long tailleOctets,
                            String empreinte) {
}

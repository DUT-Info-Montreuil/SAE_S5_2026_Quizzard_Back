package fr.iutmontreuil.quizzard.features.classement.application.dto;

/** Ligne de « Mes classements » (E4, élément 1) et du dialogue d'insertion d'une page de classement (UC11). */
public record ClassementResume(Long idClassement, String nom, int nombreQuiz, int nombreCours) {
}

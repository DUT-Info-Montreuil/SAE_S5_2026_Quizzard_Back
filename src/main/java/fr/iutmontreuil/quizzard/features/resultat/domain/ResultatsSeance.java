package fr.iutmontreuil.quizzard.features.resultat.domain;

/** Résultats détaillés d'une séance terminée (UC17) : la séance et ce qui en est calculé. */
public record ResultatsSeance(SeanceConsultee seance, ResultatSession resultat) {
}

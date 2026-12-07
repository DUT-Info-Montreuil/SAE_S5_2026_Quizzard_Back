package fr.iutmontreuil.quizzard.features.classement.domain;

/**
 * Ligne du classement projeté : pseudonyme et score, jamais une identité.
 *
 * @param evolution places gagnées (positif) ou perdues (négatif) depuis la question close précédente
 */
public record LigneClassement(int rang, String pseudonyme, int scoreTotal, int evolution) {
}

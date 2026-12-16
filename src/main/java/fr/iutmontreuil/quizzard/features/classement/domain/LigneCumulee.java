package fr.iutmontreuil.quizzard.features.classement.domain;

/**
 * Ligne d'un classement enregistré (E4) : pseudonyme et score, jamais une identité.
 *
 * @param pseudonyme     pseudonyme de la participation la plus récente de la personne
 * @param scoreTotal     somme de ses scores dans les séances closes des quiz reliés
 * @param nombreSeances  séances auxquelles elle a participé
 */
public record LigneCumulee(int rang, String pseudonyme, int scoreTotal, int nombreSeances) {
}

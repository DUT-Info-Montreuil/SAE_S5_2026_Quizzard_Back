package fr.iutmontreuil.quizzard.features.compte.domain;

/** Compte qui peut se connecter : enseignant ou administrateur (table {@code enseignant}). */
public record Enseignant(Long idEnseignant, String identifiant, String nom, String prenom, RoleCompte role) {
}

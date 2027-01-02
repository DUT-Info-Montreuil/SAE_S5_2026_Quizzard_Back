package fr.iutmontreuil.quizzard.features.compte.domain;

/** Rôle d'un compte (colonne {@code enseignant.role}). Un compte étudiant n'en a aucun : il n'ouvre jamais d'espace. */
public enum RoleCompte {
    /** Espace enseignant (E2 à E11). */
    ENSEIGNANT,
    /** Écran d'administration (E12) seulement. */
    ADMINISTRATEUR
}

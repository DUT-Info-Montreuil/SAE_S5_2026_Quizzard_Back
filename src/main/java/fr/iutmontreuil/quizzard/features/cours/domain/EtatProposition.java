package fr.iutmontreuil.quizzard.features.cours.domain;

/** État d'une position proposée dans une nouvelle version du cours (UC6), jusqu'à sa validation par l'enseignant. */
public enum EtatProposition {
    /** La page qui précède a été retrouvée au même numéro, ou la page insérée est avant la première page. */
    INCHANGEE,
    /** La page qui précède a été retrouvée, sans ambiguïté, à un autre numéro. */
    DEPLACEE,
    /** La page qui précède n'a pas été retrouvée avec certitude : à l'enseignant de contrôler. */
    A_VERIFIER
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

/** Écrans intermédiaires affichables sur l'écran projeté après la clôture d'une question (UC14, élément 16 de E3). */
public enum TypeEcran {

    /** La bonne réponse révélée. */
    BONNE_REPONSE,

    /** Le nombre d'étudiants par réponse. */
    REPARTITION,

    /** Les premières lignes du classement de la séance. */
    CLASSEMENT
}

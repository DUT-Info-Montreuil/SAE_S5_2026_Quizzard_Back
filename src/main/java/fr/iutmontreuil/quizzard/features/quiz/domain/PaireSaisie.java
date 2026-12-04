package fr.iutmontreuil.quizzard.features.quiz.domain;

/** Paire attendue d'une question « points à relier » (UC4) : l'élément de gauche va avec celui de droite. */
public record PaireSaisie(String elementGauche, String elementDroit) {
}

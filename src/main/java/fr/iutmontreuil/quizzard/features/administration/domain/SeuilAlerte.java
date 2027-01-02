package fr.iutmontreuil.quizzard.features.administration.domain;

/** Part du disque, en pourcentage, à partir de laquelle l'administrateur est alerté. */
public record SeuilAlerte(int pourcentage) {

    public SeuilAlerte {
        if (pourcentage < 1 || pourcentage > 100) {
            throw new IllegalArgumentException("Le seuil d'alerte du stockage doit être un entier de 1 à 100.");
        }
    }
}

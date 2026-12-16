package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Affichage des pages du cours pendant une séance (UC14, élément 17 de E3). Le choix reste « à confirmer avec le
 * client » (cahier des charges, « Points à clarifier », point 8).
 */
public enum AffichageCours {

    /** Le cours n'est montré que sur l'écran projeté (par défaut). */
    PROJETE_SEUL,

    /** Le cours est aussi montré sur les appareils des étudiants. */
    AUSSI_ETUDIANTS;

    /**
     * Affichage saisi par l'enseignant.
     *
     * @throws DerouleInvalideException si la valeur est absente ou inconnue
     */
    public static AffichageCours de(String valeur) {
        if (valeur != null) {
            for (AffichageCours affichage : values()) {
                if (affichage.name().equals(valeur)) {
                    return affichage;
                }
            }
        }
        throw DerouleInvalideException.affichageInconnu();
    }
}

package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Objects;

/**
 * Réglages du déroulé portés par le quiz (UC14, éléments 14, 15 et 17 de E3) : mode noté, passage à la question
 * suivante et affichage du cours en séance. Les écrans intermédiaires, eux, sont réglés question par question
 * ({@link SequenceEcrans}).
 *
 * @param estNote vrai pour un quiz noté : les étudiants se connectent avec leur compte de l'IUT (UC15)
 */
public record Deroule(boolean estNote, PassageQuestion passage, AffichageCours affichageCours) {

    /** Déroulé d'un quiz créé (UC3) : non noté, passage manuel, cours projeté seul. */
    public static final Deroule PAR_DEFAUT = new Deroule(false, PassageQuestion.manuel(), AffichageCours.PROJETE_SEUL);

    public Deroule {
        Objects.requireNonNull(passage);
        Objects.requireNonNull(affichageCours);
    }

    /**
     * Déroulé saisi par l'enseignant ; le passage a déjà été contrôlé par {@link PassageQuestion#de}.
     *
     * @throws DerouleInvalideException si l'affichage du cours est absent ou inconnu
     */
    public static Deroule creer(boolean estNote, PassageQuestion passage, String affichageCours) {
        return new Deroule(estNote, Objects.requireNonNull(passage), AffichageCours.de(affichageCours));
    }
}

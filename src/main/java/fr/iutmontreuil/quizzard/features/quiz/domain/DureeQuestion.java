package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Durée maximale de réponse propre à une question (UC13, élément 8 de E3), ou absente : la question prend alors la
 * durée par défaut de son quiz.
 *
 * @param secondes durée en secondes, ou {@code null} pour « celle du quiz »
 */
public record DureeQuestion(Integer secondes) {

    /** Bornes proposées par le cahier des charges (élément 8 de E3), à valider avec le client. */
    public static final int MINIMUM_SEC = 10;
    public static final int MAXIMUM_SEC = 600;

    /** Durée de la question, ou celle du quiz si aucune valeur n'est donnée. */
    public static DureeQuestion de(Integer dureeSec) {
        if (dureeSec != null && (dureeSec < MINIMUM_SEC || dureeSec > MAXIMUM_SEC)) {
            throw new DureeInvalideException();
        }
        return new DureeQuestion(dureeSec);
    }

    /** Vrai si la question reprend la durée par défaut du quiz. */
    public boolean estCelleDuQuiz() {
        return secondes == null;
    }
}

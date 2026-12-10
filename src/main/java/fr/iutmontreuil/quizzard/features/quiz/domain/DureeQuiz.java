package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Durée par défaut d'un quiz (UC5) : durée maximale de réponse des questions qui n'ont pas la leur. Mêmes bornes que
 * la durée d'une question ({@link DureeQuestion#MINIMUM_SEC} à {@link DureeQuestion#MAXIMUM_SEC}, à valider avec le
 * client).
 * <p>
 * Le constructeur n'accepte que des valeurs déjà enregistrées ; une saisie de l'enseignant passe par {@link #de}, qui
 * contrôle les bornes.
 *
 * @param secondes durée en secondes, strictement positive
 */
public record DureeQuiz(int secondes) {

    /** Champ de la requête qui porte la durée du quiz, désigné par l'erreur 422. */
    public static final String CHAMP = "dureeParDefautSec";

    public DureeQuiz {
        if (secondes <= 0) {
            throw new IllegalArgumentException("secondes doit être positive : " + secondes);
        }
    }

    /**
     * Durée saisie par l'enseignant (UC5, élément 8 de E3).
     *
     * @throws DureeInvalideException si la durée n'est pas entre 10 s et 600 s, sur le champ {@code dureeParDefautSec}
     */
    public static DureeQuiz de(int secondes) {
        if (secondes < DureeQuestion.MINIMUM_SEC || secondes > DureeQuestion.MAXIMUM_SEC) {
            throw new DureeInvalideException(CHAMP);
        }
        return new DureeQuiz(secondes);
    }
}

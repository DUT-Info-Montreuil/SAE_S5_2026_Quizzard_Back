package fr.iutmontreuil.quizzard.features.quiz.domain;

/**
 * Passage à la question suivante en séance (UC14, élément 15 de E3) : manuel (l'enseignant clique sur « Suivant »)
 * ou automatique, un délai après la clôture de la question.
 * <p>
 * Le constructeur n'accepte que des valeurs déjà enregistrées ; une saisie de l'enseignant passe par {@link #de}, qui
 * contrôle les bornes.
 *
 * @param automatique vrai si la question suivante s'ouvre seule
 * @param delaiSec    secondes entre la clôture de la question et l'ouverture de la suivante, {@code null} en manuel
 */
public record PassageQuestion(boolean automatique, Integer delaiSec) {

    /** Bornes du délai proposées par le dossier de conception, à valider avec le client. */
    public static final int DELAI_MINIMUM_SEC = 3;
    public static final int DELAI_MAXIMUM_SEC = 60;

    private static final PassageQuestion MANUEL = new PassageQuestion(false, null);

    /** Passage manuel : le choix par défaut. */
    public static PassageQuestion manuel() {
        return MANUEL;
    }

    /**
     * Passage saisi par l'enseignant : le délai est obligatoire en automatique, de 3 à 60 s, et absent en manuel.
     *
     * @throws DerouleInvalideException sur le champ {@code delaiPassageAutoSec}
     */
    public static PassageQuestion de(boolean automatique, Integer delaiSec) {
        if (!automatique) {
            if (delaiSec != null) {
                throw DerouleInvalideException.delaiSansPassageAutomatique();
            }
            return MANUEL;
        }
        if (delaiSec == null || delaiSec < DELAI_MINIMUM_SEC || delaiSec > DELAI_MAXIMUM_SEC) {
            throw DerouleInvalideException.delaiHorsBornes();
        }
        return new PassageQuestion(true, delaiSec);
    }
}

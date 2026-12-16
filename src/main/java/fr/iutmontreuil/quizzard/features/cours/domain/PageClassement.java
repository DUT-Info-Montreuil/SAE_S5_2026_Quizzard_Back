package fr.iutmontreuil.quizzard.features.cours.domain;

/**
 * Page de classement insérée dans une version du cours (UC11) : elle affiche un classement de l'enseignant au lieu
 * de porter une question, et se place comme une page de quiz, après la page {@code numeroPage} du PDF, au rang
 * {@code ordre} parmi les pages insérées au même endroit.
 */
public final class PageClassement {

    private Long idPage;
    private final Long idVersion;
    private final int numeroPage;
    private final int ordre;
    private final String repereTexte;
    private final Long idClassement;

    private PageClassement(Long idVersion, int numeroPage, int ordre, String repereTexte, Long idClassement) {
        this.idVersion = idVersion;
        this.numeroPage = numeroPage;
        this.ordre = ordre;
        this.repereTexte = repereTexte;
        this.idClassement = idClassement;
    }

    /**
     * Nouvelle page, position confirmée ({@code valide}). Le repère de texte est nettoyé comme celui d'une page de
     * quiz : espaces normalisés, vide remplacé par {@code null}, 300 caractères au plus.
     *
     * @throws IllegalArgumentException si idVersion ou idClassement est nul (erreur de programmation)
     */
    public static PageClassement creer(Long idVersion, int numeroPage, int ordre, String repereTexte,
                                       Long idClassement) {
        if (idVersion == null || idClassement == null) {
            throw new IllegalArgumentException("idVersion et idClassement sont obligatoires");
        }
        return new PageClassement(idVersion, numeroPage, ordre, PageQuiz.nettoyer(repereTexte), idClassement);
    }

    public boolean valide() {
        return true;
    }

    public void identifier(Long id) {
        this.idPage = id;
    }

    public Long idPage() {
        return idPage;
    }

    public Long idVersion() {
        return idVersion;
    }

    public int numeroPage() {
        return numeroPage;
    }

    public int ordre() {
        return ordre;
    }

    public String repereTexte() {
        return repereTexte;
    }

    public Long idClassement() {
        return idClassement;
    }
}

package fr.iutmontreuil.quizzard.features.cours.domain;

/**
 * Position proposée pour une page insérée dans la nouvelle version du cours (UC6), à valider par l'enseignant.
 *
 * @param numeroPagePrecedent numéro de page qu'elle avait dans la version précédente
 * @param repereTexte         repère de sa nouvelle page, ou {@code null} si cette page n'a pas de texte
 */
public record PageProposee(int numeroPage, int ordre, int numeroPagePrecedent, String repereTexte,
                           EtatProposition etat, Long idQuestion, Long idClassement) {
}

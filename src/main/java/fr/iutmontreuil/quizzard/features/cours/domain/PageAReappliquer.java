package fr.iutmontreuil.quizzard.features.cours.domain;

/**
 * Page insérée de la dernière version, à replacer dans la version suivante (UC6).
 *
 * @param repereTexte  repère enregistré, utile seulement si l'ancien PDF ne peut plus être lu ; peut être {@code null}
 * @param aVerifier    vrai si la page attendait déjà un contrôle de l'enseignant ({@link EtatProposition#A_VERIFIER})
 * @param idQuestion   question portée, ou {@code null} pour une page de classement
 * @param idClassement classement affiché, ou {@code null} pour une page de quiz
 */
public record PageAReappliquer(int numeroPage, int ordre, String repereTexte, boolean aVerifier, Long idQuestion,
                               Long idClassement) {
}

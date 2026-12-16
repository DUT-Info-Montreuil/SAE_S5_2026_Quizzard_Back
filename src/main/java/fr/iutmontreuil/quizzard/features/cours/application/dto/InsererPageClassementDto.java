package fr.iutmontreuil.quizzard.features.cours.application.dto;

/**
 * Demande d'insertion d'une page de classement (UC11). L'enseignant n'y figure pas : il est lu dans la session de
 * connexion.
 *
 * @param repereTexte texte de la page qui précède (extrait par le navigateur), facultatif
 */
public record InsererPageClassementDto(Long idCours, Long idVersion, int numeroPage, int ordre, Long idClassement,
                                       String repereTexte) {
}

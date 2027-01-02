package fr.iutmontreuil.quizzard.features.seance.application.dto;

import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;

/**
 * Compte lu dans l'annuaire de l'IUT après vérification du mot de passe. {@link #toString()} ne montre rien.
 *
 * @param etudiant vrai si le compte a le rôle étudiant
 */
public record CompteAnnuaire(IdentifiantIut identifiant, String nom, String prenom, boolean etudiant) {

    @Override
    public String toString() {
        return "CompteAnnuaire[masqué]";
    }
}

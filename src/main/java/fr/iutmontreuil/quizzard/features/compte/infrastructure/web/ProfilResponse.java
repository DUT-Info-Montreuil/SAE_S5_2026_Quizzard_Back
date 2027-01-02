package fr.iutmontreuil.quizzard.features.compte.infrastructure.web;

import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import fr.iutmontreuil.quizzard.features.compte.domain.RoleCompte;

/** Profil du compte connecté : nom affiché sur E2 et E12, rôle qui décide de l'écran d'arrivée. */
record ProfilResponse(Long idEnseignant, String nom, String prenom, RoleCompte role) {

    static ProfilResponse de(Enseignant enseignant) {
        return new ProfilResponse(enseignant.idEnseignant(), enseignant.nom(), enseignant.prenom(),
                enseignant.role());
    }
}

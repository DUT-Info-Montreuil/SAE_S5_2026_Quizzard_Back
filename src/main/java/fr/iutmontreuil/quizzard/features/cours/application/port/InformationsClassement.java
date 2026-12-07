package fr.iutmontreuil.quizzard.features.cours.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.cours.application.dto.InfosClassement;

/**
 * Lecture d'un classement de l'enseignant pour l'UC11, sans que la feature cours dépende de l'infrastructure de la
 * feature classement (même principe qu'{@code InformationsQuiz} de la séance).
 */
public interface InformationsClassement {

    /** Identifiant et nom du classement ; vide s'il n'existe pas ou appartient à un autre enseignant. */
    Optional<InfosClassement> trouverDeLEnseignant(Long idClassement, Long idEnseignant);
}

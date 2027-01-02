package fr.iutmontreuil.quizzard.features.compte.application.port;

import fr.iutmontreuil.quizzard.features.compte.domain.TentativesDepasseesException;

/**
 * Limite des échecs de connexion successifs, par identifiant. Une tentative est comptée avant la vérification du mot de
 * passe, puis effacée si elle réussit : des requêtes simultanées ne dépassent donc pas la limite.
 */
public interface LimiteurTentatives {

    /** @throws TentativesDepasseesException si l'identifiant est bloqué (429) */
    void tenter(String identifiant);

    /** Connexion réussie : remet le compteur à zéro. */
    void reussite(String identifiant);
}

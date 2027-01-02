package fr.iutmontreuil.quizzard.features.seance.application.port;

import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDeTentativesException;

/**
 * Limite les échecs de connexion d'un identifiant dans une séance (UC15). Jamais par adresse IP : les étudiants d'une
 * même salle peuvent partager la même.
 * <p>
 * La tentative est comptée dès {@link #verifier}, avant la réponse de l'annuaire : des requêtes simultanées ne
 * dépassent donc pas la limite. L'appelant donne ensuite l'issue par l'une des trois autres méthodes.
 */
public interface LimiteurTentatives {

    /** @throws TropDeTentativesException si l'identifiant est bloqué dans cette séance */
    void verifier(Long idSession, IdentifiantIut identifiant);

    /** Connexion refusée : la durée du blocage repart de maintenant. */
    void echec(Long idSession, IdentifiantIut identifiant);

    /** Connexion réussie : remet le compteur à zéro. */
    void succes(Long idSession, IdentifiantIut identifiant);

    /** L'annuaire n'a pas répondu : la tentative ne compte pas. */
    void annuler(Long idSession, IdentifiantIut identifiant);
}

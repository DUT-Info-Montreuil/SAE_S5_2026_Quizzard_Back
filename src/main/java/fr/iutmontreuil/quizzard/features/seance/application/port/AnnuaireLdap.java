package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.seance.application.dto.CompteAnnuaire;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;

/** Annuaire LDAP de l'IUT, en lecture seule : les étudiants d'un quiz noté s'y authentifient (UC15). */
public interface AnnuaireLdap {

    /**
     * Vrai si l'annuaire répond dans le délai imparti. Une erreur de connexion renvoie faux : le cas d'usage décide
     * alors s'il exige l'autorisation de l'enseignant.
     */
    boolean estDisponible();

    /**
     * Vérifie le mot de passe et lit le compte. L'appel peut durer plusieurs secondes : jamais dans une transaction.
     *
     * @return vide si l'identifiant est inconnu ou le mot de passe faux
     * @throws AnnuaireInjoignableException si l'annuaire ne répond pas ou n'est pas configuré
     */
    Optional<CompteAnnuaire> authentifier(IdentifiantIut identifiant, String motDePasse);
}

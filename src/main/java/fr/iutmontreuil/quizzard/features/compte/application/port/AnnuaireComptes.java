package fr.iutmontreuil.quizzard.features.compte.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;

/**
 * Vérification d'un identifiant et d'un mot de passe (UC1). Aujourd'hui : comptes provisoires de l'application. L'annuaire
 * LDAP de l'IUT les remplacera derrière ce port, sans changer le cas d'usage.
 */
public interface AnnuaireComptes {

    /**
     * Le compte, ou rien si l'identifiant est inconnu, le mot de passe faux ou le compte sans rôle enseignant ni
     * administrateur. Le mot de passe n'est ni conservé ni journalisé.
     */
    Optional<Enseignant> authentifier(String identifiant, String motDePasse);
}

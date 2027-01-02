package fr.iutmontreuil.quizzard.features.seance.infrastructure.ldap;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages de l'annuaire de l'IUT, lus dans {@code quizzard.ldap.*} (variables {@code LDAP_…}, docs/ARCHITECTURE.md §6).
 * Les valeurs exactes sont à obtenir de M. Groff.
 *
 * @param url                 adresse en {@code ldaps://}
 * @param compteDn            compte de lecture, qui cherche la fiche de l'étudiant
 * @param base                branche où chercher les comptes
 * @param attributIdentifiant attribut qui porte l'identifiant de connexion
 * @param attributRole        attribut (ou groupe, {@code memberOf}) qui marque les étudiants
 * @param valeurEtudiant      valeur de {@code attributRole} pour un étudiant
 */
@ConfigurationProperties("quizzard.ldap")
record ReglagesLdap(String url, String compteDn, String compteMotDePasse, String base, String attributIdentifiant,
                    String attributNom, String attributPrenom, String attributRole, String valeurEtudiant) {

    /** Vrai si rien ne manque pour chercher un compte. */
    boolean estComplet() {
        return !url.isBlank() && !compteDn.isBlank() && !compteMotDePasse.isEmpty() && !base.isBlank();
    }

    @Override
    public String toString() {
        // Jamais le mot de passe du compte de lecture dans un log.
        return "ReglagesLdap[masqués]";
    }
}

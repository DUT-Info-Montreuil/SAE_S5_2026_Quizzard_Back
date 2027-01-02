package fr.iutmontreuil.quizzard.features.seance.infrastructure.ldap;

import java.time.Duration;
import java.util.Hashtable;
import java.util.Optional;

import javax.naming.Context;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.NamingSecurityException;
import javax.naming.OperationNotSupportedException;
import javax.naming.PartialResultException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import javax.naming.directory.InvalidAttributeValueException;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.seance.application.dto.CompteAnnuaire;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireInjoignableException;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireLdap;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;

/**
 * Annuaire de l'IUT, en liaison chiffrée ({@code ldaps://}) et en lecture seule, avec un délai court par échange.
 * <p>
 * Vérifier un compte (UC15) : chercher sa fiche avec le compte de lecture, puis ouvrir une liaison avec cette fiche et
 * le mot de passe reçu. Le mot de passe et l'identifiant ne vont jamais dans les logs.
 * <p>
 * Sans réglages complets ({@link ReglagesLdap}), ou avec une adresse non chiffrée, l'annuaire est considéré comme
 * indisponible : un quiz noté demande alors l'autorisation de l'enseignant.
 */
@Component
@EnableConfigurationProperties(ReglagesLdap.class)
class LdapAnnuaire implements AnnuaireLdap {

    private static final Duration DELAI = Duration.ofSeconds(2);
    private static final Logger journal = LoggerFactory.getLogger("metier");

    private final ReglagesLdap reglages;

    LdapAnnuaire(ReglagesLdap reglages) {
        this.reglages = reglages;
    }

    /**
     * Ouvre une liaison avec le compte de lecture : si elle est refusée, aucun étudiant ne peut se connecter et
     * l'annuaire compte comme indisponible.
     */
    @Override
    public boolean estDisponible() {
        if (!estUtilisable()) {
            return false;
        }
        try {
            ouvrir(liaison(reglages.compteDn(), reglages.compteMotDePasse())).close();
            return true;
        } catch (NamingException e) {
            signalerPanne(e);
            return false;
        }
    }

    @Override
    public Optional<CompteAnnuaire> authentifier(IdentifiantIut identifiant, String motDePasse) {
        if (motDePasse == null || motDePasse.isEmpty()) {
            // Beaucoup d'annuaires acceptent une liaison sans mot de passe et la traitent comme anonyme.
            return Optional.empty();
        }
        if (!estUtilisable()) {
            throw new AnnuaireInjoignableException();
        }
        try {
            SearchResult fiche = chercher(identifiant);
            if (fiche == null) {
                journal.info("annuaire_compte_inconnu");
                return Optional.empty();
            }
            if (!motDePasseAccepte(fiche.getNameInNamespace(), motDePasse)) {
                journal.info("annuaire_mot_de_passe_refuse");
                return Optional.empty();
            }
            return Optional.of(versCompte(fiche.getAttributes(), identifiant));
        } catch (NamingException e) {
            signalerPanne(e);
            throw new AnnuaireInjoignableException();
        }
    }

    private boolean estUtilisable() {
        if (!reglages.estComplet()) {
            return false;
        }
        if (!reglages.url().strip().regionMatches(true, 0, "ldaps://", 0, "ldaps://".length())) {
            journal.warn("annuaire_ignore_liaison_non_chiffree");
            return false;
        }
        return true;
    }

    /** Fiche de cet identifiant avec les seuls attributs utiles, ou {@code null}. */
    private SearchResult chercher(IdentifiantIut identifiant) throws NamingException {
        SearchControls options = new SearchControls();
        options.setSearchScope(SearchControls.SUBTREE_SCOPE);
        options.setTimeLimit((int) DELAI.toMillis());
        options.setReturningAttributes(new String[] {reglages.attributIdentifiant(), reglages.attributNom(),
                reglages.attributPrenom(), reglages.attributRole()});

        DirContext annuaire = ouvrir(liaison(reglages.compteDn(), reglages.compteMotDePasse()));
        try {
            // Avec un paramètre {0}, JNDI échappe les caractères spéciaux du filtre (injection LDAP).
            NamingEnumeration<SearchResult> fiches = annuaire.search(reglages.base(),
                    "(" + reglages.attributIdentifiant() + "={0})", new Object[] {identifiant.valeur()}, options);
            try {
                return fiches.hasMore() ? fiches.next() : null;
            } catch (PartialResultException e) {
                // Aucune fiche ici, seulement un renvoi vers un autre annuaire (Active Directory) : il n'est pas suivi.
                return null;
            } finally {
                fiches.close();
            }
        } finally {
            annuaire.close();
        }
    }

    /** Liaison avec la fiche et le mot de passe ; une panne remonte, pour ne pas passer pour un mauvais mot de passe. */
    private boolean motDePasseAccepte(String fiche, String motDePasse) throws NamingException {
        try {
            ouvrir(liaison(fiche, motDePasse)).close();
            return true;
        } catch (NamingSecurityException | OperationNotSupportedException | InvalidAttributeValueException e) {
            // L'annuaire a répondu non : mot de passe faux, ou compte verrouillé ou expiré selon le serveur.
            return false;
        }
    }

    private CompteAnnuaire versCompte(Attributes fiche, IdentifiantIut demande) throws NamingException {
        String identifiant = premiereValeur(fiche, reglages.attributIdentifiant());
        return new CompteAnnuaire(identifiant == null ? demande : IdentifiantIut.de(identifiant),
                premiereValeur(fiche, reglages.attributNom()), premiereValeur(fiche, reglages.attributPrenom()),
                aLeRoleEtudiant(fiche.get(reglages.attributRole())));
    }

    private boolean aLeRoleEtudiant(Attribute roles) throws NamingException {
        for (int i = 0; roles != null && i < roles.size(); i++) {
            if (reglages.valeurEtudiant().equalsIgnoreCase(String.valueOf(roles.get(i)))) {
                return true;
            }
        }
        return false;
    }

    private static String premiereValeur(Attributes fiche, String nom) throws NamingException {
        Attribute attribut = fiche.get(nom);
        return attribut == null || attribut.size() == 0 ? null : String.valueOf(attribut.get(0));
    }

    private Hashtable<String, String> liaison(String dn, String motDePasse) {
        Hashtable<String, String> liaison = new Hashtable<>();
        liaison.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
        liaison.put(Context.PROVIDER_URL, reglages.url().strip());
        liaison.put(Context.SECURITY_AUTHENTICATION, "simple");
        liaison.put(Context.SECURITY_PRINCIPAL, dn);
        liaison.put(Context.SECURITY_CREDENTIALS, motDePasse);
        liaison.put("com.sun.jndi.ldap.connect.timeout", String.valueOf(DELAI.toMillis()));
        liaison.put("com.sun.jndi.ldap.read.timeout", String.valueOf(DELAI.toMillis()));
        return liaison;
    }

    /** Ouvre la liaison, mot de passe compris. Redéfinie par les tests, qui n'ont pas d'annuaire. */
    DirContext ouvrir(Hashtable<String, String> liaison) throws NamingException {
        return new InitialDirContext(liaison);
    }

    /** Seule la classe de l'erreur est écrite : son message peut contenir le nom de la fiche, donc l'identifiant. */
    private static void signalerPanne(NamingException e) {
        journal.atWarn().addKeyValue("exception", e.getClass().getSimpleName()).log("annuaire_indisponible");
    }
}

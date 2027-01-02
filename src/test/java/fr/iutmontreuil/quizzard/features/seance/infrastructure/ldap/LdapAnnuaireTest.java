package fr.iutmontreuil.quizzard.features.seance.infrastructure.ldap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

import javax.naming.AuthenticationException;
import javax.naming.CommunicationException;
import javax.naming.Context;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import fr.iutmontreuil.quizzard.features.seance.application.dto.CompteAnnuaire;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireInjoignableException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;

/** Aucun annuaire n'est disponible pendant les tests : les liaisons JNDI sont simulées. */
@ExtendWith(OutputCaptureExtension.class)
class LdapAnnuaireTest {

    private static final String COMPTE_LECTURE = "cn=lecture,dc=iut";
    private static final String FICHE = "uid=adupont,ou=etudiants,dc=iut";
    private static final IdentifiantIut IDENTIFIANT = IdentifiantIut.de("adupont");

    private final DirContext contexte = mock(DirContext.class);
    @SuppressWarnings("unchecked")
    private final NamingEnumeration<SearchResult> fiches = mock(NamingEnumeration.class);
    private final List<Hashtable<String, String>> liaisons = new ArrayList<>();
    private NamingException refusDeLEtudiant;

    private final LdapAnnuaire annuaire = new LdapAnnuaire(reglages("ldaps://annuaire.test")) {
        @Override
        DirContext ouvrir(Hashtable<String, String> liaison) throws NamingException {
            liaisons.add(liaison);
            if (refusDeLEtudiant != null && !COMPTE_LECTURE.equals(liaison.get(Context.SECURITY_PRINCIPAL))) {
                throw refusDeLEtudiant;
            }
            return contexte;
        }
    };

    @BeforeEach
    void preparer() throws NamingException {
        when(contexte.search(any(String.class), any(String.class), any(Object[].class), any(SearchControls.class)))
                .thenReturn(fiches);
        fiche("ADupont", "member", "student");
    }

    // ---- Disponibilité ----

    @Test
    void sans_reglages_complets_l_annuaire_est_indisponible() {
        assertThat(new LdapAnnuaire(reglages("  ")).estDisponible()).isFalse();
        LdapAnnuaire sansCompte = new LdapAnnuaire(new ReglagesLdap("ldaps://annuaire.test", "", "", "dc=iut", "uid",
                "sn", "givenName", "eduPersonAffiliation", "student"));
        assertThat(sansCompte.estDisponible()).isFalse();
        assertThatThrownBy(() -> sansCompte.authentifier(IDENTIFIANT, "secret"))
                .isInstanceOf(AnnuaireInjoignableException.class);
    }

    @Test
    void une_liaison_non_chiffree_est_refusee() {
        LdapAnnuaire nonChiffre = new LdapAnnuaire(reglages("ldap://127.0.0.1:389"));

        assertThat(nonChiffre.estDisponible()).isFalse();
        assertThatThrownBy(() -> nonChiffre.authentifier(IDENTIFIANT, "secret"))
                .isInstanceOf(AnnuaireInjoignableException.class);
    }

    @Test
    void un_annuaire_qui_ne_repond_pas_est_indisponible() {
        // Le port 1 n'écoute pas.
        LdapAnnuaire enPanne = new LdapAnnuaire(reglages("ldaps://127.0.0.1:1"));

        assertThat(enPanne.estDisponible()).isFalse();
        assertThatThrownBy(() -> enPanne.authentifier(IDENTIFIANT, "secret"))
                .isInstanceOf(AnnuaireInjoignableException.class);
    }

    // ---- Vérification d'un compte ----

    @Test
    void le_compte_est_cherche_avec_le_compte_de_lecture_puis_verifie_avec_le_mot_de_passe_recu() throws Exception {
        CompteAnnuaire compte = annuaire.authentifier(IDENTIFIANT, "secret").orElseThrow();

        assertThat(compte).isEqualTo(new CompteAnnuaire(IDENTIFIANT, "Dupont", "Alice", true));
        assertThat(liaisons).extracting(l -> l.get(Context.SECURITY_PRINCIPAL)).containsExactly(COMPTE_LECTURE, FICHE);
        assertThat(liaisons).extracting(l -> l.get(Context.SECURITY_CREDENTIALS))
                .containsExactly("secret-lecture", "secret");
        // L'identifiant est un paramètre du filtre : JNDI l'échappe.
        verify(contexte).search(eq("dc=iut"), eq("(uid={0})"), eq(new Object[] {"adupont"}),
                any(SearchControls.class));
    }

    @Test
    void un_compte_sans_la_valeur_etudiant_n_est_pas_etudiant() throws Exception {
        fiche("adupont", "staff");

        assertThat(annuaire.authentifier(IDENTIFIANT, "secret").orElseThrow().etudiant()).isFalse();
    }

    @Test
    void un_identifiant_inconnu_ne_donne_aucun_compte() throws Exception {
        when(fiches.hasMore()).thenReturn(false);

        assertThat(annuaire.authentifier(IDENTIFIANT, "secret")).isEmpty();
        assertThat(liaisons).hasSize(1);
    }

    @Test
    void un_mot_de_passe_faux_ne_donne_aucun_compte() {
        refusDeLEtudiant = new AuthenticationException("49");

        assertThat(annuaire.authentifier(IDENTIFIANT, "faux")).isEmpty();
    }

    @Test
    void une_panne_pendant_la_verification_n_est_pas_un_mot_de_passe_faux(CapturedOutput logs) {
        refusDeLEtudiant = new CommunicationException("panne sur " + FICHE);

        assertThatThrownBy(() -> annuaire.authentifier(IDENTIFIANT, "secret"))
                .isInstanceOf(AnnuaireInjoignableException.class);
        assertThat(logs.getAll()).contains("annuaire_indisponible").doesNotContain("adupont").doesNotContain("secret");
    }

    @Test
    void un_mot_de_passe_vide_est_refuse_sans_appeler_l_annuaire() {
        assertThat(annuaire.authentifier(IDENTIFIANT, "")).isEmpty();
        assertThat(annuaire.authentifier(IDENTIFIANT, null)).isEmpty();
        assertThat(liaisons).isEmpty();
    }

    @Test
    void les_reglages_ne_montrent_pas_le_mot_de_passe_de_lecture() {
        assertThat(reglages("ldaps://annuaire.test").toString()).doesNotContain("secret-lecture");
    }

    private void fiche(String identifiant, String... roles) throws NamingException {
        BasicAttributes attributs = new BasicAttributes(true);
        attributs.put("uid", identifiant);
        attributs.put("sn", "Dupont");
        attributs.put("givenName", "Alice");
        BasicAttribute role = new BasicAttribute("eduPersonAffiliation");
        List.of(roles).forEach(role::add);
        attributs.put(role);
        SearchResult fiche = new SearchResult("uid=adupont", null, attributs);
        fiche.setNameInNamespace(FICHE);
        when(fiches.hasMore()).thenReturn(true);
        when(fiches.next()).thenReturn(fiche);
    }

    private static ReglagesLdap reglages(String url) {
        return new ReglagesLdap(url, COMPTE_LECTURE, "secret-lecture", "dc=iut", "uid", "sn", "givenName",
                "eduPersonAffiliation", "student");
    }
}

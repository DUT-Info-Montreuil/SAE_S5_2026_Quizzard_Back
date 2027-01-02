package fr.iutmontreuil.quizzard.features.compte.infrastructure.provisoire;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.compte.application.port.AnnuaireComptes;
import fr.iutmontreuil.quizzard.features.compte.application.port.EnseignantRepository;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import fr.iutmontreuil.quizzard.features.compte.domain.RoleCompte;

/**
 * Comptes provisoires de l'application ({@code origine_compte = LOCAL}), en attendant l'annuaire LDAP de l'IUT. Ils
 * viennent de {@code COMPTES_PROVISOIRES} : des comptes séparés par {@code ;}, chacun écrit
 * {@code identifiant|ROLE|prénom|nom|mot de passe}.
 * <p>
 * Au démarrage, la table {@code enseignant} est alignée sur cette liste : seule l'empreinte BCrypt du mot de passe est
 * enregistrée, et un compte retiré de la liste ne peut plus se connecter (sa ligne reste, avec ses cours). Un compte
 * venu de l'annuaire n'est jamais modifié.
 */
@Component
class ComptesProvisoires implements AnnuaireComptes {

    private static final int NB_CHAMPS = 5;

    record Compte(String identifiant, RoleCompte role, String prenom, String nom, String motDePasse) {

        /** Sans le mot de passe. */
        @Override
        public String toString() {
            return "Compte[role=" + role + "]";
        }
    }

    private final JdbcClient jdbc;
    private final EnseignantRepository enseignants;
    private final Clock horloge;
    private final List<Compte> comptes;
    private final PasswordEncoder encodeur = new BCryptPasswordEncoder();
    /** Comparée quand le compte n'existe pas : la durée de la réponse ne révèle pas quels comptes existent. */
    private final String empreinteLeurre = encodeur.encode("compte inexistant");

    ComptesProvisoires(JdbcClient jdbc, EnseignantRepository enseignants, Clock horloge,
                       @Value("${quizzard.comptes-provisoires}") String comptes) {
        this.jdbc = jdbc;
        this.enseignants = enseignants;
        this.horloge = horloge;
        this.comptes = lire(comptes);
    }

    /** @throws IllegalArgumentException liste mal écrite : le démarrage échoue, sans recopier la valeur fautive */
    static List<Compte> lire(String texte) {
        List<Compte> comptes = new ArrayList<>();
        for (String ligne : texte.split(";")) {
            if (!ligne.isBlank()) {
                comptes.add(compte(ligne, comptes.size() + 1));
            }
        }
        return comptes;
    }

    private static Compte compte(String ligne, int numero) {
        String[] champs = Arrays.stream(ligne.split("\\|", NB_CHAMPS)).map(String::strip).toArray(String[]::new);
        boolean complet = champs.length == NB_CHAMPS && Arrays.stream(champs).noneMatch(String::isEmpty);
        RoleCompte role = complet ? Arrays.stream(RoleCompte.values())
                .filter(r -> r.name().equals(champs[1])).findFirst().orElse(null) : null;
        if (role == null) {
            throw new IllegalArgumentException("COMPTES_PROVISOIRES : compte n° " + numero
                    + " mal écrit, attendu identifiant|ENSEIGNANT ou ADMINISTRATEUR|prénom|nom|mot de passe");
        }
        return new Compte(champs[0].toLowerCase(Locale.ROOT), role, champs[2], champs[3], champs[4]);
    }

    /** Après les données de démonstration, qui créent leurs enseignants au démarrage sans mot de passe. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    void enregistrer() {
        jdbc.sql("UPDATE enseignant SET mot_de_passe_hash = NULL WHERE mot_de_passe_hash IS NOT NULL").update();
        for (Compte compte : comptes) {
            jdbc.sql("""
                            INSERT INTO enseignant (identifiant_ldap, nom, prenom, origine_compte, role,
                                                    mot_de_passe_hash, date_creation)
                            VALUES (:identifiant, :nom, :prenom, 'LOCAL', :role, :empreinte, :maintenant)
                            ON CONFLICT (identifiant_ldap) DO UPDATE
                               SET nom = EXCLUDED.nom, prenom = EXCLUDED.prenom, role = EXCLUDED.role,
                                   mot_de_passe_hash = EXCLUDED.mot_de_passe_hash
                             WHERE enseignant.origine_compte = 'LOCAL'
                            """)
                    .param("identifiant", compte.identifiant())
                    .param("nom", compte.nom())
                    .param("prenom", compte.prenom())
                    .param("role", compte.role().name())
                    .param("empreinte", encodeur.encode(compte.motDePasse()))
                    .param("maintenant", LocalDateTime.now(horloge))
                    .update();
        }
    }

    @Override
    public Optional<Enseignant> authentifier(String identifiant, String motDePasse) {
        Optional<String> empreinte = jdbc.sql("""
                        SELECT mot_de_passe_hash FROM enseignant
                         WHERE identifiant_ldap = :identifiant AND mot_de_passe_hash IS NOT NULL
                        """)
                .param("identifiant", identifiant)
                .query(String.class)
                .optional();
        boolean correct = encodeur.matches(motDePasse, empreinte.orElse(empreinteLeurre));
        return correct && empreinte.isPresent() ? enseignants.trouverParIdentifiant(identifiant) : Optional.empty();
    }
}

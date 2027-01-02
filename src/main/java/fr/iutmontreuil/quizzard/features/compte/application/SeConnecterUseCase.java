package fr.iutmontreuil.quizzard.features.compte.application;

import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import fr.iutmontreuil.quizzard.features.compte.application.port.AnnuaireComptes;
import fr.iutmontreuil.quizzard.features.compte.application.port.LimiteurTentatives;
import fr.iutmontreuil.quizzard.features.compte.application.port.SessionConnexion;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import fr.iutmontreuil.quizzard.features.compte.domain.IdentifiantsInvalidesException;
import fr.iutmontreuil.quizzard.features.compte.domain.TentativesDepasseesException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Cas d'utilisation UC1 « S'authentifier » : limite les tentatives, vérifie l'identifiant et le mot de passe, ouvre la
 * session et trace la connexion. Un refus n'est tracé que dans les logs, sans l'identifiant saisi (donnée personnelle,
 * et parfois un mot de passe tapé dans le mauvais champ).
 * <p>
 * Sans transaction : la vérification du mot de passe est volontairement lente et ne doit pas retenir une connexion à la
 * base.
 */
@Service
public class SeConnecterUseCase {

    private final AnnuaireComptes annuaire;
    private final LimiteurTentatives tentatives;
    private final SessionConnexion session;
    private final JournalEvenements journal;

    public SeConnecterUseCase(AnnuaireComptes annuaire, LimiteurTentatives tentatives, SessionConnexion session,
                              JournalEvenements journal) {
        this.annuaire = annuaire;
        this.tentatives = tentatives;
        this.session = session;
        this.journal = journal;
    }

    /**
     * @throws TentativesDepasseesException   identifiant bloqué après trop d'échecs (429)
     * @throws IdentifiantsInvalidesException identifiant inconnu, mot de passe faux ou compte sans rôle (401)
     */
    public Enseignant executer(String identifiantSaisi, String motDePasse) {
        // Même forme partout : changer la casse ne doit pas contourner la limite de tentatives.
        String identifiant = identifiantSaisi.strip().toLowerCase(Locale.ROOT);
        try {
            tentatives.tenter(identifiant);
        } catch (TentativesDepasseesException e) {
            journal.regleRefusee("connexion_bloquee", Map.of());
            throw e;
        }
        Enseignant enseignant = annuaire.authentifier(identifiant, motDePasse).orElseThrow(() -> {
            journal.regleRefusee("connexion_refusee", Map.of());
            return new IdentifiantsInvalidesException();
        });
        tentatives.reussite(identifiant);
        // La session d'abord : le journal y lit l'acteur de l'action.
        session.ouvrir(enseignant);
        journal.actionSensible("connexion", Map.of("cible", enseignant.idEnseignant()));
        return enseignant;
    }
}

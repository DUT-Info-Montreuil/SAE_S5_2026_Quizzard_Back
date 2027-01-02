package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import fr.iutmontreuil.quizzard.features.seance.application.dto.AuthentifierEtudiantDto;
import fr.iutmontreuil.quizzard.features.seance.application.dto.CompteAnnuaire;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ParticipantRejoint;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireInjoignableException;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireLdap;
import fr.iutmontreuil.quizzard.features.seance.application.port.LimiteurTentatives;
import fr.iutmontreuil.quizzard.features.seance.application.port.SessionQuizRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantsRefusesException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentiteParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.Pseudonyme;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDeTentativesException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Cas d'utilisation UC15 « S'authentifier à un quiz noté » : l'étudiant entre avec son compte de l'IUT.
 * <p>
 * Pas de transaction ici : l'annuaire peut mettre plusieurs secondes à répondre, et chaque étudiant garderait une
 * connexion à la base pendant ce temps. L'écriture est déléguée à {@link EnregistrementEntreeNotee}.
 * <p>
 * Le mot de passe ne sert qu'à l'appel de l'annuaire : il n'est ni enregistré ni journalisé.
 */
@Service
public class AuthentifierEtudiantUseCase {

    private final SessionQuizRepository sessions;
    private final LimiteurTentatives limiteur;
    private final AnnuaireLdap annuaire;
    private final EnregistrementEntreeNotee enregistrement;
    private final JournalEvenements journal;

    public AuthentifierEtudiantUseCase(SessionQuizRepository sessions, LimiteurTentatives limiteur,
                                       AnnuaireLdap annuaire, EnregistrementEntreeNotee enregistrement,
                                       JournalEvenements journal) {
        this.sessions = sessions;
        this.limiteur = limiteur;
        this.annuaire = annuaire;
        this.enregistrement = enregistrement;
        this.journal = journal;
    }

    /**
     * @throws SessionIntrouvableException      le code d'accès ne correspond à aucune séance (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.SessionCloseException séance close (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.CompteInutileException quiz non noté (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.IdentiteInvalideException identifiant mal formé (422)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeInvalideException pseudonyme invalide (422)
     * @throws TropDeTentativesException        identifiant bloqué un moment (429)
     * @throws IdentifiantsRefusesException     compte inconnu, mot de passe faux ou compte non étudiant (401)
     * @throws ConnexionIutImpossibleException  l'annuaire ne répond pas (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException trop d'entrées depuis cet appareil (429)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeDejaPrisException pseudonyme déjà pris (409)
     */
    public ParticipantRejoint executer(AuthentifierEtudiantDto dto) {
        SessionQuiz session = sessions.trouverParCodeAcces(dto.codeAcces())
                .orElseThrow(SessionIntrouvableException::new);
        EnregistrementEntreeNotee.verifierEntree(session, journal);
        IdentifiantIut identifiant = IdentifiantIut.de(dto.identifiant());
        Pseudonyme pseudonyme = Pseudonyme.facultatif(dto.pseudonyme());

        CompteAnnuaire compte = verifierCompte(session, identifiant, dto.motDePasse());
        return enregistrement.enregistrer(session.idSession(),
                IdentiteParticipant.verifiee(compte.identifiant(), compte.nom(), compte.prenom()), pseudonyme,
                dto.appareil());
    }

    /** Compte étudiant dont le mot de passe est juste ; tout autre résultat est un refus. */
    private CompteAnnuaire verifierCompte(SessionQuiz session, IdentifiantIut identifiant, String motDePasse) {
        Long idSession = session.idSession();
        try {
            limiteur.verifier(idSession, identifiant);
        } catch (TropDeTentativesException e) {
            refuser("trop_de_tentatives", idSession);
            throw e;
        }

        Optional<CompteAnnuaire> compte;
        try {
            compte = annuaire.authentifier(identifiant, motDePasse);
        } catch (AnnuaireInjoignableException e) {
            limiteur.annuler(idSession, identifiant);
            refuser("annuaire_indisponible", idSession);
            throw new ConnexionIutImpossibleException(session.identiteNonVerifieeAutorisee());
        }

        if (compte.isEmpty() || !compte.get().etudiant()) {
            // Un compte sans rôle étudiant compte aussi comme un échec : sinon, l'absence de blocage révélerait que le
            // mot de passe est juste.
            limiteur.echec(idSession, identifiant);
            refuser(compte.isEmpty() ? "identifiants" : "role", idSession);
            throw new IdentifiantsRefusesException();
        }
        limiteur.succes(idSession, identifiant);
        return compte.get();
    }

    private void refuser(String cause, Long idSession) {
        journal.regleRefusee("connexion_refusee_" + cause, Map.of("idSession", idSession));
    }
}

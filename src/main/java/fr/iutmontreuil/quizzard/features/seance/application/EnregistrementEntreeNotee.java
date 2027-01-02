package fr.iutmontreuil.quizzard.features.seance.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.seance.application.dto.ParticipantRejoint;
import fr.iutmontreuil.quizzard.features.seance.application.port.DiffuseurConnectes;
import fr.iutmontreuil.quizzard.features.seance.application.port.EntreeParticipantRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.GenerateurJeton;
import fr.iutmontreuil.quizzard.features.seance.application.port.LimiteurEntrees;
import fr.iutmontreuil.quizzard.features.seance.application.port.SessionQuizRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.CompteInutileException;
import fr.iutmontreuil.quizzard.features.seance.domain.ConditionsEntree;
import fr.iutmontreuil.quizzard.features.seance.domain.ConnexionIutRequiseException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantDejaPresentException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentiteParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.JetonParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantEntrant;
import fr.iutmontreuil.quizzard.features.seance.domain.Pseudonyme;
import fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeDejaPrisException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionCloseException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Écriture commune aux deux entrées d'un quiz noté (UC15), dans une transaction courte ouverte après l'appel à
 * l'annuaire. La séance est verrouillée : deux connexions simultanées du même compte passent l'une après l'autre, la
 * première crée le participant et la seconde reprend sa place.
 * <p>
 * Journal : l'entrée est une action sensible, avec l'identifiant de l'étudiant comme acteur (jamais dans les logs).
 * Les refus ({@code connexion_refusee_…}) vont dans les logs seulement, avec l'identifiant de séance.
 */
@Component
public class EnregistrementEntreeNotee {

    private final SessionQuizRepository sessions;
    private final EntreeParticipantRepository participants;
    private final LimiteurEntrees limiteur;
    private final GenerateurJeton generateurJeton;
    private final DiffuseurConnectes diffuseur;
    private final JournalEvenements journal;
    private final Clock horloge;

    public EnregistrementEntreeNotee(SessionQuizRepository sessions, EntreeParticipantRepository participants,
                                     LimiteurEntrees limiteur, GenerateurJeton generateurJeton,
                                     DiffuseurConnectes diffuseur, JournalEvenements journal, Clock horloge) {
        this.sessions = sessions;
        this.participants = participants;
        this.limiteur = limiteur;
        this.generateurJeton = generateurJeton;
        this.diffuseur = diffuseur;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * Crée le participant ou, si son compte vérifié est déjà dans la séance, lui rend sa place avec un nouveau jeton :
     * l'ancien ne vaut plus rien, et le pseudonyme, le score et l'identité ne changent pas.
     *
     * @param pseudonyme pseudonyme demandé, ou {@code null} pour en recevoir un ; ignoré à la reprise
     * @param appareil   appareil d'où vient la demande ; une reprise ne compte pas comme une entrée
     * @throws SessionCloseException           la séance a été close pendant l'appel à l'annuaire (409)
     * @throws ConnexionIutRequiseException    entrée non vérifiée dont l'autorisation vient d'être retirée (409)
     * @throws IdentifiantDejaPresentException entrée non vérifiée d'un identifiant déjà présent (409)
     * @throws TropDEntreesException           trop d'entrées depuis cet appareil dans la séance (429)
     * @throws PseudonymeDejaPrisException     pseudonyme déjà pris, avec une proposition (409)
     */
    @Transactional
    public ParticipantRejoint enregistrer(Long idSession, IdentiteParticipant identite, Pseudonyme pseudonyme,
                                         UUID appareil) {
        // L'enseignant a pu clore la séance ou retirer son autorisation pendant l'appel à l'annuaire.
        SessionQuiz session = sessions.trouverPourEntree(idSession).orElseThrow(SessionIntrouvableException::new);
        verifierEntree(session, journal);
        if (!identite.verifiee()) {
            verifierNonVerifiesAutorises(session, journal);
        }

        String jeton = generateurJeton.generer();
        String empreinte = JetonParticipant.empreinte(jeton);
        LocalDateTime maintenant = LocalDateTime.now(horloge);

        Optional<ParticipantEntrant> present =
                participants.trouverParIdentifiant(idSession, identite.identifiant());
        if (present.isPresent()) {
            if (!identite.verifiee()) {
                journal.regleRefusee("connexion_refusee_deja_present", Map.of("idSession", idSession));
                throw new IdentifiantDejaPresentException();
            }
            participants.remplacerJeton(present.get().idParticipant(), empreinte, maintenant);
            return entre(present.get(), identite, jeton, true);
        }

        compterEntree(idSession, appareil);
        ParticipantEntrant nouveau = participants.enregistrer(ParticipantEntrant.rejoindreQuizNote(idSession,
                choisirPseudonyme(idSession, pseudonyme), identite, empreinte, maintenant));
        ParticipantRejoint resultat = entre(nouveau, identite, jeton, false);
        diffuseur.signalerConnectes(session.codeAcces(), participants.compter(idSession));
        return resultat;
    }

    /** Vérifie que la séance accepte une connexion (séance ouverte, quiz noté) et trace le refus. */
    static void verifierEntree(SessionQuiz session, JournalEvenements journal) {
        try {
            ConditionsEntree.verifierEntreeAvecCompte(session);
        } catch (SessionCloseException e) {
            journal.regleRefusee("connexion_refusee_session_close", Map.of("idSession", session.idSession()));
            throw e;
        } catch (CompteInutileException e) {
            journal.regleRefusee("connexion_refusee_quiz_non_note", Map.of("idSession", session.idSession()));
            throw e;
        }
    }

    /** Vérifie que l'enseignant autorise les entrées non vérifiées et trace le refus. */
    static void verifierNonVerifiesAutorises(SessionQuiz session, JournalEvenements journal) {
        if (!session.identiteNonVerifieeAutorisee()) {
            journal.regleRefusee("connexion_refusee_non_autorisee", Map.of("idSession", session.idSession()));
            throw new ConnexionIutRequiseException();
        }
    }

    private void compterEntree(Long idSession, UUID appareil) {
        try {
            limiteur.compter(idSession, appareil);
        } catch (TropDEntreesException e) {
            journal.regleRefusee("connexion_refusee_appareil", Map.of("idSession", idSession));
            throw e;
        }
    }

    private Pseudonyme choisirPseudonyme(Long idSession, Pseudonyme demande) {
        Set<String> pris = participants.pseudonymesDeLaSession(idSession);
        if (demande == null) {
            return Pseudonyme.attribuer(pris);
        }
        if (pris.contains(demande.valeur())) {
            journal.regleRefusee("connexion_refusee_pseudonyme_pris", Map.of("idSession", idSession));
            throw new PseudonymeDejaPrisException(demande.proposerAlternative(pris));
        }
        return demande;
    }

    private ParticipantRejoint entre(ParticipantEntrant participant, IdentiteParticipant identite, String jeton,
                                     boolean reprise) {
        journal.actionSensible(identite.verifiee() ? "etudiant_connecte" : "etudiant_entre_non_verifie",
                identite.identifiant().valeur(),
                Map.of("cible", participant.idSession(), "idParticipant", participant.idParticipant(),
                        "reprise", reprise));
        return new ParticipantRejoint(participant.idParticipant(), jeton, participant.pseudonyme().valeur());
    }
}

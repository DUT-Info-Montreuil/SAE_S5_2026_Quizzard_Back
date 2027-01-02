package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.Map;

import org.springframework.stereotype.Service;

import fr.iutmontreuil.quizzard.features.seance.application.dto.EntrerNonVerifieDto;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ParticipantRejoint;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireLdap;
import fr.iutmontreuil.quizzard.features.seance.application.port.SessionQuizRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.ConnexionIutRequiseException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentiteParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.Pseudonyme;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Entrée de secours d'un quiz noté (UC15) : l'annuaire ne répond pas et l'enseignant autorise les identités non
 * vérifiées. Le participant est signalé dans les résultats. Pas de transaction pendant l'appel à l'annuaire, comme
 * dans {@link AuthentifierEtudiantUseCase}.
 */
@Service
public class EntrerNonVerifieUseCase {

    private final SessionQuizRepository sessions;
    private final AnnuaireLdap annuaire;
    private final EnregistrementEntreeNotee enregistrement;
    private final JournalEvenements journal;

    public EntrerNonVerifieUseCase(SessionQuizRepository sessions, AnnuaireLdap annuaire,
                                   EnregistrementEntreeNotee enregistrement, JournalEvenements journal) {
        this.sessions = sessions;
        this.annuaire = annuaire;
        this.enregistrement = enregistrement;
        this.journal = journal;
    }

    /**
     * @throws SessionIntrouvableException  le code d'accès ne correspond à aucune séance (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.SessionCloseException séance close (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.CompteInutileException quiz non noté (409)
     * @throws ConnexionIutRequiseException entrée non autorisée, ou annuaire de nouveau disponible (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.IdentiteInvalideException identifiant, nom ou prénom mal formé (422)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeInvalideException pseudonyme invalide (422)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantDejaPresentException identifiant déjà présent (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException trop d'entrées depuis cet appareil (429)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeDejaPrisException pseudonyme déjà pris (409)
     */
    public ParticipantRejoint executer(EntrerNonVerifieDto dto) {
        SessionQuiz session = sessions.trouverParCodeAcces(dto.codeAcces())
                .orElseThrow(SessionIntrouvableException::new);
        EnregistrementEntreeNotee.verifierEntree(session, journal);
        EnregistrementEntreeNotee.verifierNonVerifiesAutorises(session, journal);
        if (annuaire.estDisponible()) {
            journal.regleRefusee("connexion_refusee_annuaire_disponible", Map.of("idSession", session.idSession()));
            throw new ConnexionIutRequiseException();
        }
        IdentiteParticipant identite = IdentiteParticipant.declaree(IdentifiantIut.de(dto.identifiant()), dto.nom(),
                dto.prenom());
        return enregistrement.enregistrer(session.idSession(), identite, Pseudonyme.facultatif(dto.pseudonyme()),
                dto.appareil());
    }
}

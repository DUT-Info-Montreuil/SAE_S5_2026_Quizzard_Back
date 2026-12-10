package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ParticipantConnecte;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipantSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.RangParticipant;
import fr.iutmontreuil.quizzard.features.classement.domain.SeanceAClasser;
import fr.iutmontreuil.quizzard.features.classement.domain.SessionClasseeIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.JetonParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantInvalideException;

/**
 * UC12 « Consulter le classement », reprise de l'étudiant (écran E9) : au chargement de E9 et après chaque
 * reconnexion STOMP, le broker ne rejouant pas les messages manqués. Retrouve le participant par son jeton, puis
 * refait le calcul de la dernière question close. L'étudiant ne reçoit que sa propre ligne.
 */
@Service
public class ConsulterMonRangUseCase {

    /** Longueur maximale d'un code d'accès (SESSION_QUIZ.code_acces). */
    static final int LONGUEUR_MAX_CODE = 32;

    private final ParticipantSeanceRepository participants;
    private final ClassementSeanceRepository seances;

    public ConsulterMonRangUseCase(ParticipantSeanceRepository participants, ClassementSeanceRepository seances) {
        this.participants = participants;
        this.seances = seances;
    }

    /**
     * @param jeton jeton du participant (en-tête {@code X-Jeton-Participant}), ou {@code null}
     * @return le rang du participant, {@code rang} nul si aucune question n'est encore close
     * @throws SessionClasseeIntrouvableException aucune séance ne porte ce code (404 {@code SESSION_INTROUVABLE})
     * @throws ParticipantInvalideException        jeton absent, inconnu, remplacé, d'une autre séance, ou séance close (401)
     */
    @Transactional(readOnly = true)
    public RangParticipant executer(String codeAcces, String jeton) {
        if (codeAcces == null || codeAcces.isBlank() || codeAcces.length() > LONGUEUR_MAX_CODE) {
            throw new SessionClasseeIntrouvableException();
        }
        ParticipantConnecte participant = participant(codeAcces, jeton);
        if (participant.etatSession() == EtatSession.CLOTUREE) {
            // Le jeton ne vaut plus rien une fois la séance close : E9 garde le dernier rang reçu.
            throw new ParticipantInvalideException();
        }
        SeanceAClasser seance = seances.trouver(participant.idSession())
                // Séance supprimée entre les deux lectures.
                .orElseThrow(ParticipantInvalideException::new);
        return RangParticipant.calculer(seance, seances.scores(seance.idSession(), seance.idQuestionOuverte(),
                seance.idQuestionDerniereCloture()), participant.idParticipant());
    }

    /** Code inconnu : 404 ; code connu mais jeton qui n'en désigne aucun participant : 401. */
    private ParticipantConnecte participant(String codeAcces, String jeton) {
        Optional<ParticipantConnecte> trouve = jeton == null || jeton.isBlank()
                ? Optional.empty()
                : participants.trouverParJeton(codeAcces, JetonParticipant.empreinte(jeton));
        if (trouve.isPresent()) {
            return trouve.get();
        }
        if (!participants.existeSeance(codeAcces)) {
            throw new SessionClasseeIntrouvableException();
        }
        throw new ParticipantInvalideException();
    }
}

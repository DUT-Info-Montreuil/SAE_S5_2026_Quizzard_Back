package fr.iutmontreuil.quizzard.features.classement.application;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.DiffuseurClassement;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipantSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.ScoreAClasser;
import fr.iutmontreuil.quizzard.features.classement.domain.SeanceAClasser;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC12 « Consulter le classement », publication à la clôture d'une question : calcule le classement projeté (même
 * calcul que {@code GET /api/sessions/{idSession}/classement}, UC11) et le diffuse à l'écran projeté, puis trace la
 * durée (objectif : moins de 2 s après la clôture, cahier des charges §4.5). Pas une action sensible.
 */
@Service
public class PublierClassementUseCase {

    private final ParticipantSeanceRepository participants;
    private final ClassementSeanceRepository seances;
    private final DiffuseurClassement diffuseur;
    private final JournalEvenements journal;
    private final Clock horloge;

    public PublierClassementUseCase(ParticipantSeanceRepository participants, ClassementSeanceRepository seances,
                                    DiffuseurClassement diffuseur, JournalEvenements journal, Clock horloge) {
        this.participants = participants;
        this.seances = seances;
        this.diffuseur = diffuseur;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * Appelé après la validation de la transaction de clôture : une transaction de lecture séparée
     * ({@code REQUIRES_NEW}) évite de rejoindre celle qui vient de se terminer. Séance close, inconnue ou sans
     * participant : rien n'est diffusé (dossier de conception, UC12).
     *
     * @param codeAcces destination du message ; jamais dans un log
     */
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public void executer(Long idSession, String codeAcces) {
        long debut = horloge.millis();
        Optional<EtatSession> etat = participants.etat(idSession);
        Optional<SeanceAClasser> seance = seances.trouver(idSession);
        if (etat.isEmpty() || seance.isEmpty()) {
            nonPublie(idSession, "seance_introuvable");
            return;
        }
        if (etat.get() != EtatSession.EN_COURS) {
            nonPublie(idSession, "seance_non_en_cours");
            return;
        }
        SeanceAClasser lue = seance.get();
        List<ScoreAClasser> scores = seances.scores(lue.idSession(), lue.idQuestionOuverte(),
                lue.idQuestionDerniereCloture());
        if (scores.isEmpty()) {
            nonPublie(idSession, "aucun_participant");
            return;
        }
        ClassementProjete classement = ClassementProjete.calculer(lue, scores);
        diffuseur.diffuserClassement(codeAcces, classement);
        journal.evenement("classement_publie", Map.of(
                "idSession", idSession,
                "position", classement.position(),
                "nbParticipants", classement.nombreParticipants(),
                "dureeMs", horloge.millis() - debut));
    }

    private void nonPublie(Long idSession, String raison) {
        journal.evenement("classement_non_publie", Map.of("idSession", idSession, "raison", raison));
    }
}

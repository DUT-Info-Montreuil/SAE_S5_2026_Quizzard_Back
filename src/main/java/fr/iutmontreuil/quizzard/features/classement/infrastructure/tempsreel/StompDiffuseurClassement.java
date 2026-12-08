package fr.iutmontreuil.quizzard.features.classement.infrastructure.tempsreel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.classement.application.port.DiffuseurClassement;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.infrastructure.web.ClassementSeanceResponse;

/**
 * Diffusion STOMP du classement projeté, avec le corps de {@code GET /api/sessions/{idSession}/classement}. Appelée
 * après la validation de la transaction de clôture ({@link EcouteurQuestionCloturee}) : rien n'est annoncé pour une
 * clôture annulée. Les étudiants ne peuvent pas s'abonner à cette destination ({@code JetonParticipantInterceptor}
 * de la feature {@code seance} la leur refuse).
 */
@Component
class StompDiffuseurClassement implements DiffuseurClassement {

    private static final Logger journal = LoggerFactory.getLogger("metier");

    private final SimpMessagingTemplate messagerie;

    StompDiffuseurClassement(SimpMessagingTemplate messagerie) {
        this.messagerie = messagerie;
    }

    @Override
    public void diffuserClassement(String codeAcces, ClassementProjete classement) {
        try {
            messagerie.convertAndSend("/topic/sessions/" + codeAcces + "/classement",
                    ClassementSeanceResponse.de(classement));
        } catch (RuntimeException e) {
            // Ni le code d'accès ni les pseudonymes dans le log ; l'écran relit le classement par l'API.
            journal.atWarn().addKeyValue("canal", "classement")
                    .addKeyValue("exception", e.getClass().getSimpleName())
                    .log("diffusion_classement_echouee");
        }
    }
}

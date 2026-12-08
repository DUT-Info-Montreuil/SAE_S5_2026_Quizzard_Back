package fr.iutmontreuil.quizzard.features.classement.infrastructure.tempsreel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import fr.iutmontreuil.quizzard.features.classement.application.PublierClassementUseCase;
import fr.iutmontreuil.quizzard.shared.application.evenement.QuestionCloturee;

/**
 * Reçoit la clôture d'une question (UC7) une fois sa transaction validée : aucune réponse ne peut plus arriver et
 * toutes les réponses acceptées sont lisibles. Lance la publication du classement projeté (UC12).
 * <p>
 * Une erreur n'est jamais remontée : la question est déjà close et la clôture ne doit pas échouer pour le
 * classement. Elle est tracée ({@code classement_non_publie}) et la publication est retentée une fois ; à défaut,
 * l'écran projeté relit le classement par l'API.
 */
@Component
class EcouteurQuestionCloturee {

    static final int TENTATIVES = 2;

    private static final Logger journal = LoggerFactory.getLogger("metier");

    private final PublierClassementUseCase publier;

    EcouteurQuestionCloturee(PublierClassementUseCase publier) {
        this.publier = publier;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void surQuestionCloturee(QuestionCloturee evt) {
        for (int tentative = 1; tentative <= TENTATIVES; tentative++) {
            try {
                publier.executer(evt.idSession(), evt.codeAcces());
                return;
            } catch (RuntimeException e) {
                // Ni code d'accès ni pseudonyme : des identifiants et la classe de l'exception.
                journal.atWarn().addKeyValue("idSession", evt.idSession())
                        .addKeyValue("position", evt.position())
                        .addKeyValue("tentative", tentative)
                        .addKeyValue("exception", e.getClass().getSimpleName())
                        .log("classement_non_publie");
            }
        }
    }
}

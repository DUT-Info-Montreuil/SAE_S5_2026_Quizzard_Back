package fr.iutmontreuil.quizzard.shared.infrastructure.evenement;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.shared.application.port.PublicateurEvenements;

/** Événements métier publiés par le bus d'événements de Spring ({@code @TransactionalEventListener} côté écouteur). */
@Component
class SpringPublicateurEvenements implements PublicateurEvenements {

    private final ApplicationEventPublisher publicateur;

    SpringPublicateurEvenements(ApplicationEventPublisher publicateur) {
        this.publicateur = publicateur;
    }

    @Override
    public void publier(Object evenement) {
        publicateur.publishEvent(evenement);
    }
}

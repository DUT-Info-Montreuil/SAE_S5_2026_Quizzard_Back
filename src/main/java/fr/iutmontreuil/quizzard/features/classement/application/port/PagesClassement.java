package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.time.LocalDateTime;

/**
 * Pages de classement insérées dans les cours (UC11), retirées quand leur classement est supprimé : la feature
 * classement ne dépend pas de l'infrastructure de la feature cours.
 */
public interface PagesClassement {

    /**
     * Retire toutes les pages du classement, resserre les rangs des pages restées au même endroit et date la
     * modification des cours touchés.
     *
     * @return nombre de pages retirées
     */
    int retirerToutes(Long idClassement, LocalDateTime maintenant);
}

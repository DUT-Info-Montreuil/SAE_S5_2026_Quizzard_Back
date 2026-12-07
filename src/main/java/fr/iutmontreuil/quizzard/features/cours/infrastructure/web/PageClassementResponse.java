package fr.iutmontreuil.quizzard.features.cours.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.cours.application.dto.PageClassementInseree;

/**
 * Réponse 201 de l'insertion d'une page de classement (UC11), calquée sur {@link PageQuizResponse} : la page créée,
 * son classement et la liste à jour des pages insérées de la version.
 */
record PageClassementResponse(
        Long idPage,
        Long idClassement,
        String nomClassement,
        int numeroPage,
        int ordre,
        List<PageResponse> pages) {

    static PageClassementResponse de(PageClassementInseree r) {
        return new PageClassementResponse(r.page().idPage(), r.classement().idClassement(), r.classement().nom(),
                r.page().numeroPage(), r.page().ordre(), PageResponse.de(r.pages()));
    }
}

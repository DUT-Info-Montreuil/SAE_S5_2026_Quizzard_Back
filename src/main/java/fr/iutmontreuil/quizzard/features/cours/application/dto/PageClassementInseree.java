package fr.iutmontreuil.quizzard.features.cours.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.cours.domain.PageClassement;
import fr.iutmontreuil.quizzard.features.cours.domain.PageInseree;

/** Résultat de l'insertion (UC11) : la page créée, son classement et la liste à jour des pages de la version. */
public record PageClassementInseree(PageClassement page, InfosClassement classement, List<PageInseree> pages) {
}

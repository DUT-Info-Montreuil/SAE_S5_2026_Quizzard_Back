package fr.iutmontreuil.quizzard.features.cours.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.cours.domain.PageInseree;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionImportee;

/** Résultat de l'import (UC6) : la version créée et ses pages, aux positions proposées, dans l'ordre d'affichage. */
public record VersionReappliquee(Long idCours, VersionImportee version, List<PageInseree> pages) {
}

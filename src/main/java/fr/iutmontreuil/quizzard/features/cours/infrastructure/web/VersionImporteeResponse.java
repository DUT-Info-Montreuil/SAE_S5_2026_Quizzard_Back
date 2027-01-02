package fr.iutmontreuil.quizzard.features.cours.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.cours.application.dto.VersionReappliquee;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionImportee;

/**
 * Réponse 201 de l'import d'une nouvelle version (UC6).
 *
 * @param nbPages pages du nouveau PDF
 * @param pages   pages insérées, aux positions proposées ; vide si le cours n'en a aucune
 */
record VersionImporteeResponse(Long idCours, Long idVersion, int numeroVersion, int nbPages,
                               List<PageResponse> pages) {

    static VersionImporteeResponse de(VersionReappliquee resultat) {
        VersionImportee version = resultat.version();
        return new VersionImporteeResponse(resultat.idCours(), version.idVersion(), version.numero(),
                version.nbPages(), PageResponse.de(resultat.pages()));
    }
}

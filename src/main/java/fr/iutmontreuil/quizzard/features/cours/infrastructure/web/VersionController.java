package fr.iutmontreuil.quizzard.features.cours.infrastructure.web;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import fr.iutmontreuil.quizzard.features.cours.application.ImporterVersionUseCase;
import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;
import fr.iutmontreuil.quizzard.features.cours.application.ValiderPositionsUseCase;
import fr.iutmontreuil.quizzard.features.cours.application.dto.ImporterVersionDto;

/**
 * UC6 « Réutiliser les quiz d'un cours modifié » : importer une nouvelle version du PDF (E2), puis valider les positions
 * proposées (aperçu d'E3). Déplacer ou retirer une page pendant l'aperçu : {@link PagesController}.
 */
@RestController
class VersionController {

    private final ImporterVersionUseCase importerVersion;
    private final ValiderPositionsUseCase validerPositions;

    VersionController(ImporterVersionUseCase importerVersion, ValiderPositionsUseCase validerPositions) {
        this.importerVersion = importerVersion;
        this.validerPositions = validerPositions;
    }

    @PostMapping(path = "/api/cours/{idCours}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<VersionImporteeResponse> importer(@PathVariable Long idCours,
                                                     @RequestPart("fichier") MultipartFile fichier) {
        try (InputStream contenu = fichier.getInputStream()) {
            return ResponseEntity.created(URI.create("/api/cours/" + idCours))
                    .body(VersionImporteeResponse.de(importerVersion.executer(
                            new ImporterVersionDto(idCours, fichier.getOriginalFilename(), contenu))));
        } catch (IOException e) {
            throw new StockageFichierException("Lecture du fichier reçu impossible.", e);
        }
    }

    /** {@code 200} avec les pages de la version, toutes validées ; un second appel renvoie la même réponse. */
    @PostMapping("/api/cours/{idCours}/versions/{idVersion}/pages/validation")
    List<PageResponse> valider(@PathVariable Long idCours, @PathVariable Long idVersion) {
        return PageResponse.de(validerPositions.executer(idCours, idVersion));
    }
}

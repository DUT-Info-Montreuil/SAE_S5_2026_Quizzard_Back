package fr.iutmontreuil.quizzard.features.administration.infrastructure.web;

import java.time.Clock;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.administration.application.SuivreStockageUseCase;

/**
 * UC19 « Suivre l'espace de stockage » (écran E12) : une route par bloc de l'écran, sans paramètre. Spring Security
 * réserve {@code /api/admin/**} à l'administrateur (401 sans session, 403 pour un enseignant).
 */
@RestController
class StockageController {

    private final SuivreStockageUseCase suivreStockage;
    private final Clock horloge;

    StockageController(SuivreStockageUseCase suivreStockage, Clock horloge) {
        this.suivreStockage = suivreStockage;
        this.horloge = horloge;
    }

    /** {@code 200} avec l'occupation du disque ; l'appel est journalisé comme une consultation de E12. */
    @GetMapping("/api/admin/stockage")
    OccupationResponse occupation() {
        return OccupationResponse.de(suivreStockage.occupation());
    }

    /** {@code 200} avec les cours et les quiz de tous les enseignants, du plus volumineux au plus léger. */
    @GetMapping("/api/admin/contenus")
    List<ContenuResponse> contenus() {
        return suivreStockage.contenus().stream().map(c -> ContenuResponse.de(c, horloge.getZone())).toList();
    }

    /** {@code 200} avec les fichiers orphelins, du plus volumineux au plus léger. */
    @GetMapping("/api/admin/fichiers/orphelins")
    List<FichierOrphelinResponse> orphelins() {
        return suivreStockage.orphelins().stream().map(f -> FichierOrphelinResponse.de(f, horloge.getZone())).toList();
    }

    /** {@code 200} avec les 50 dernières actions d'administration, la plus récente d'abord. */
    @GetMapping("/api/admin/journal")
    List<ActionResponse> journal() {
        return suivreStockage.journal().stream().map(a -> ActionResponse.de(a, horloge.getZone())).toList();
    }
}

package fr.iutmontreuil.quizzard.features.cours.infrastructure.web;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.cours.application.InsererPageClassementUseCase;
import fr.iutmontreuil.quizzard.features.cours.application.dto.InsererPageClassementDto;
import fr.iutmontreuil.quizzard.features.cours.application.dto.PageClassementInseree;
import jakarta.validation.Valid;

/**
 * UC11 « Intégrer le classement au cours » (écran E3). Réservé à l'enseignant connecté, propriétaire du cours et du
 * classement ; l'enseignant est lu dans la session, jamais dans la requête.
 */
@RestController
class PageClassementController {

    private final InsererPageClassementUseCase insererPageClassement;

    PageClassementController(InsererPageClassementUseCase insererPageClassement) {
        this.insererPageClassement = insererPageClassement;
    }

    @PostMapping("/api/cours/{idCours}/versions/{idVersion}/pages")
    ResponseEntity<PageClassementResponse> inserer(@PathVariable Long idCours, @PathVariable Long idVersion,
                                                   @Valid @RequestBody InsererPageClassementRequete requete) {
        PageClassementInseree resultat = insererPageClassement.executer(new InsererPageClassementDto(idCours,
                idVersion, requete.numeroPage(), requete.ordre(), requete.idClassement(), requete.repereTexte()));
        URI adresse = URI.create("/api/cours/" + idCours + "/pages/" + resultat.page().idPage());
        return ResponseEntity.created(adresse).body(PageClassementResponse.de(resultat));
    }
}

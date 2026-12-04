package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.quiz.application.TesterMotifExempleUseCase;
import fr.iutmontreuil.quizzard.features.quiz.domain.MotifSaisi;
import jakarta.validation.Valid;

/**
 * UC4, « test d'un exemple » (élément 13 de E3) : l'enseignant vérifie qu'un motif accepte une réponse avant
 * d'enregistrer la question. Aucune écriture ; réservé à un enseignant connecté.
 */
@RestController
class MotifController {

    private final TesterMotifExempleUseCase testerMotif;

    MotifController(TesterMotifExempleUseCase testerMotif) {
        this.testerMotif = testerMotif;
    }

    /** Réponse du test : le motif accepte-t-il l'exemple normalisé ? */
    record MotifCorrespondResponse(boolean correspond) {
    }

    @PostMapping("/api/motifs/test")
    ResponseEntity<MotifCorrespondResponse> tester(@Valid @RequestBody TesterMotifExempleRequete requete) {
        boolean correspond = testerMotif.executer(new MotifSaisi(requete.motif(), requete.modeMotif()),
                requete.exemple());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new MotifCorrespondResponse(correspond));
    }
}

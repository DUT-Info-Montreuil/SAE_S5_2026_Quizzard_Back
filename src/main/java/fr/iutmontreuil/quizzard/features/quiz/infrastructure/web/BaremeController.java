package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.quiz.application.ParametrerBaremeUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ParametrerBaremeDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.QuestionParametree;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import jakarta.validation.Valid;

/**
 * UC13 « Paramétrer le barème d'une question » (écran E3, éléments 8 et 12, bouton « Enregistrer »). Réservé à
 * l'enseignant connecté, propriétaire du cours de la question ; l'enseignant est lu dans la session, jamais dans la
 * requête. Route idempotente : renvoyer les mêmes valeurs ne change rien.
 */
@RestController
class BaremeController {

    private final ParametrerBaremeUseCase parametrerBareme;
    private final EnseignantConnecte enseignantConnecte;

    BaremeController(ParametrerBaremeUseCase parametrerBareme, EnseignantConnecte enseignantConnecte) {
        this.parametrerBareme = parametrerBareme;
        this.enseignantConnecte = enseignantConnecte;
    }

    @PutMapping("/api/questions/{idQuestion}/bareme")
    ResponseEntity<BaremeResponse> parametrer(@PathVariable Long idQuestion,
                                              @Valid @RequestBody ParametrerBaremeRequete requete) {
        QuestionParametree resultat = parametrerBareme.executer(new ParametrerBaremeDto(idQuestion,
                enseignantConnecte.idEnseignant(), requete.pointsMax(), requete.decroissanceTemps(),
                requete.pointsPartiels(), requete.dureeSec()));
        return ResponseEntity.ok(BaremeMapper.versReponse(resultat));
    }
}

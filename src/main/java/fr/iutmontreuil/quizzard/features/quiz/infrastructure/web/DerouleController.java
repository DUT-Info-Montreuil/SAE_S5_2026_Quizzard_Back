package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.quiz.application.ConfigurerDerouleUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.LireDerouleUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ConfigurerDerouleDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DerouleConfigure;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.infrastructure.web.CorpsIllisibleEnRequeteInvalide;
import jakarta.validation.Valid;

/**
 * UC14 « Configurer le déroulé du quiz » (écran E3, éléments 14 à 17, bouton « Enregistrer ») : lire le déroulé à
 * l'ouverture de l'éditeur, puis l'enregistrer en une requête. Réservé à l'enseignant connecté, propriétaire du cours
 * du quiz ; l'enseignant est lu dans la session, jamais dans la requête. L'enregistrement est idempotent.
 */
@RestController
class DerouleController {

    private final LireDerouleUseCase lireDeroule;
    private final ConfigurerDerouleUseCase configurerDeroule;
    private final EnseignantConnecte enseignantConnecte;

    DerouleController(LireDerouleUseCase lireDeroule, ConfigurerDerouleUseCase configurerDeroule,
                      EnseignantConnecte enseignantConnecte) {
        this.lireDeroule = lireDeroule;
        this.configurerDeroule = configurerDeroule;
        this.enseignantConnecte = enseignantConnecte;
    }

    @GetMapping("/api/quiz/{idQuiz}/deroule")
    ResponseEntity<DerouleResponse> lire(@PathVariable Long idQuiz) {
        DerouleConfigure resultat = lireDeroule.executer(idQuiz, enseignantConnecte.idEnseignant());
        return ResponseEntity.ok(DerouleMapper.versReponse(resultat));
    }

    @PutMapping("/api/quiz/{idQuiz}/deroule")
    @CorpsIllisibleEnRequeteInvalide
    ResponseEntity<DerouleResponse> parametrer(@PathVariable Long idQuiz,
                                               @Valid @RequestBody ConfigurerDerouleRequete requete) {
        DerouleConfigure resultat = configurerDeroule.executer(new ConfigurerDerouleDto(idQuiz,
                enseignantConnecte.idEnseignant(), requete.estNote(), requete.passageAutomatique(),
                requete.delaiPassageAutoSec(), requete.affichageCours(),
                DerouleMapper.versEcrans(requete.ecransParQuestion())));
        return ResponseEntity.ok(DerouleMapper.versReponse(resultat));
    }
}

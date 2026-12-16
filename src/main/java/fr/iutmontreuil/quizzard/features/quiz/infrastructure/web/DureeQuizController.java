package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.quiz.application.DefinirDureeQuizUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.LireDureeQuizUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DefinirDureeQuizDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DureesQuiz;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import jakarta.validation.Valid;

/**
 * UC5 « Définir la durée du quiz » (écran E3, élément 8, bouton « Enregistrer ») : lire la durée par défaut du quiz
 * et la durée effective de ses questions, puis enregistrer la durée par défaut. Réservé à l'enseignant connecté,
 * propriétaire du cours du quiz ; l'enseignant est lu dans la session, jamais dans la requête. L'enregistrement est
 * idempotent : renvoyer la même durée ne change rien. La durée propre d'une question se règle avec son barème (UC13).
 */
@RestController
class DureeQuizController {

    private final LireDureeQuizUseCase lireDuree;
    private final DefinirDureeQuizUseCase definirDuree;
    private final EnseignantConnecte enseignantConnecte;

    DureeQuizController(LireDureeQuizUseCase lireDuree, DefinirDureeQuizUseCase definirDuree,
                        EnseignantConnecte enseignantConnecte) {
        this.lireDuree = lireDuree;
        this.definirDuree = definirDuree;
        this.enseignantConnecte = enseignantConnecte;
    }

    @GetMapping("/api/quiz/{idQuiz}/duree")
    ResponseEntity<DureeQuizResponse> lire(@PathVariable Long idQuiz) {
        DureesQuiz resultat = lireDuree.executer(idQuiz, enseignantConnecte.idEnseignant());
        return ResponseEntity.ok(DureeQuizResponse.de(resultat));
    }

    @PutMapping("/api/quiz/{idQuiz}/duree")
    ResponseEntity<DureeQuizResponse> definir(@PathVariable Long idQuiz,
                                              @Valid @RequestBody DefinirDureeQuizRequete requete) {
        DureesQuiz resultat = definirDuree.executer(new DefinirDureeQuizDto(idQuiz,
                enseignantConnecte.idEnseignant(), requete.dureeParDefautSec()));
        return ResponseEntity.ok(DureeQuizResponse.de(resultat));
    }
}

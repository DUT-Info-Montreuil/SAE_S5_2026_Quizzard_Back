package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.quiz.application.ArchiverQuestionUseCase;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * Supprimer une question depuis l'éditeur E3 : elle est archivée et sa page retirée de la dernière version du cours.
 * Réservé à l'enseignant connecté, propriétaire du cours de la question ; l'enseignant est lu dans la session, jamais
 * dans la requête.
 */
@RestController
class ArchivageQuestionController {

    private final ArchiverQuestionUseCase archiverQuestion;
    private final EnseignantConnecte enseignantConnecte;

    ArchivageQuestionController(ArchiverQuestionUseCase archiverQuestion, EnseignantConnecte enseignantConnecte) {
        this.archiverQuestion = archiverQuestion;
        this.enseignantConnecte = enseignantConnecte;
    }

    /** 204 sans corps. */
    @DeleteMapping("/api/questions/{idQuestion}")
    ResponseEntity<Void> archiver(@PathVariable Long idQuestion) {
        archiverQuestion.executer(idQuestion, enseignantConnecte.idEnseignant());
        return ResponseEntity.noContent().build();
    }
}

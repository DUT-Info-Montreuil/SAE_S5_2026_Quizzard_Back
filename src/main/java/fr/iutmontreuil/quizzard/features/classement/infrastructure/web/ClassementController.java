package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.classement.application.ListerClassementsUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;

/**
 * « Mes classements » de l'enseignant connecté, lu dans la session de connexion. Seule la liste existe : créer,
 * modifier et supprimer un classement viendront avec l'UC10.
 */
@RestController
class ClassementController {

    private final ListerClassementsUseCase listerClassements;

    ClassementController(ListerClassementsUseCase listerClassements) {
        this.listerClassements = listerClassements;
    }

    @GetMapping("/api/classements")
    List<ClassementResume> lister() {
        return listerClassements.executer();
    }
}

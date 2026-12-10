package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * « Mes classements » (E4, élément 1) : nom, nombre de quiz et nombre de cours de chaque classement de
 * l'enseignant connecté. Lu aussi par le dialogue d'insertion d'une page de classement (UC11).
 */
@Service
public class ListerClassementsUseCase {

    private final EnseignantConnecte enseignant;
    private final ClassementRepository classements;

    public ListerClassementsUseCase(EnseignantConnecte enseignant, ClassementRepository classements) {
        this.enseignant = enseignant;
        this.classements = classements;
    }

    @Transactional(readOnly = true)
    public List<ClassementResume> executer() {
        return classements.listerDeLEnseignant(enseignant.idEnseignant());
    }
}

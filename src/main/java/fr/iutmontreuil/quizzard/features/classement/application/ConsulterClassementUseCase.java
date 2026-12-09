package fr.iutmontreuil.quizzard.features.classement.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/** Détail d'un classement (E4) : quiz reliés et lignes recalculées. Réservé à l'enseignant propriétaire. */
@Service
public class ConsulterClassementUseCase {

    private final EnseignantConnecte enseignant;
    private final ClassementRepository classements;
    private final LectureDetailClassement detail;

    public ConsulterClassementUseCase(EnseignantConnecte enseignant, ClassementRepository classements,
                                      LectureDetailClassement detail) {
        this.enseignant = enseignant;
        this.classements = classements;
        this.detail = detail;
    }

    /** @throws ClassementIntrouvableException classement inexistant ou d'un autre enseignant (404) */
    @Transactional(readOnly = true)
    public ClassementDetaille executer(Long idClassement) {
        return detail.de(classements.trouverDeLEnseignant(idClassement, enseignant.idEnseignant())
                .orElseThrow(ClassementIntrouvableException::new));
    }
}

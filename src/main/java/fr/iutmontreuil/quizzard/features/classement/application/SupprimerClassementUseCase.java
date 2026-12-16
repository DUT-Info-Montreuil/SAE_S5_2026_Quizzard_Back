package fr.iutmontreuil.quizzard.features.classement.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.PagesClassement;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Supprimer un classement (E4). Ses pages de classement insérées dans les cours (UC11) sont retirées dans la même
 * transaction ; les quiz, les séances et leurs scores ne sont pas touchés (l'historique reste intact). Action
 * sensible journalisée.
 */
@Service
public class SupprimerClassementUseCase {

    private final EnseignantConnecte enseignant;
    private final ClassementRepository classements;
    private final PagesClassement pages;
    private final JournalEvenements journal;
    private final Clock horloge;

    public SupprimerClassementUseCase(EnseignantConnecte enseignant, ClassementRepository classements,
                                      PagesClassement pages, JournalEvenements journal, Clock horloge) {
        this.enseignant = enseignant;
        this.classements = classements;
        this.pages = pages;
        this.journal = journal;
        this.horloge = horloge;
    }

    /** @throws ClassementIntrouvableException classement inexistant ou d'un autre enseignant (404) */
    @Transactional
    public void executer(Long idClassement) {
        Classement classement = classements.trouverPourModification(idClassement, enseignant.idEnseignant())
                .orElseThrow(ClassementIntrouvableException::new);
        int pagesRetirees = pages.retirerToutes(classement.idClassement(), LocalDateTime.now(horloge));
        classements.supprimer(classement.idClassement());
        journal.actionSensible("classement_supprime", Map.of("cible", "classement " + classement.idClassement(),
                "pagesRetirees", pagesRetirees));
    }
}

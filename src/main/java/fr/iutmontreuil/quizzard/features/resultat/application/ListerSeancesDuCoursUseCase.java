package fr.iutmontreuil.quizzard.features.resultat.application;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.domain.CoursIntrouvableException;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ResultatRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceResumee;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * UC17, historique d'un cours (E10, élément 1) : ses séances terminées, de la plus récente à la plus ancienne, même si
 * le cours ou le quiz est archivé. Lecture seule, non journalisée ; les filtres sont appliqués par le front.
 */
@Service
public class ListerSeancesDuCoursUseCase {

    private final ResultatRepository resultats;
    private final EnseignantConnecte enseignant;

    ListerSeancesDuCoursUseCase(ResultatRepository resultats, EnseignantConnecte enseignant) {
        this.resultats = resultats;
        this.enseignant = enseignant;
    }

    /** @throws CoursIntrouvableException cours inexistant ou d'un autre enseignant (404, même réponse) */
    @Transactional(readOnly = true)
    public List<SeanceResumee> executer(Long idCours) {
        if (!resultats.coursAppartient(idCours, enseignant.idEnseignant())) {
            throw new CoursIntrouvableException();
        }
        return resultats.seancesCloturees(idCours);
    }
}

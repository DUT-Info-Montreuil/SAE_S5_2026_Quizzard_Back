package fr.iutmontreuil.quizzard.features.cours.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.port.CoursRepository;
import fr.iutmontreuil.quizzard.features.cours.application.port.PageInsereeRepository;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursIntrouvableException;
import fr.iutmontreuil.quizzard.features.cours.domain.PageInseree;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * Valide en une fois les positions encore proposées de la dernière version du cours (UC6, bouton « Valider » de
 * l'aperçu d'E3) : les quiz du cours peuvent de nouveau être lancés. Sans position à valider, rien n'est écrit.
 */
@Service
public class ValiderPositionsUseCase {

    private final EnseignantConnecte enseignant;
    private final CoursRepository cours;
    private final PageInsereeRepository pages;
    private final JournalEvenements journal;
    private final Clock horloge;

    public ValiderPositionsUseCase(EnseignantConnecte enseignant, CoursRepository cours, PageInsereeRepository pages,
                                   JournalEvenements journal, Clock horloge) {
        this.enseignant = enseignant;
        this.cours = cours;
        this.pages = pages;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @return les pages de la version, dans l'ordre d'affichage
     * @throws CoursIntrouvableException                                                 cours inexistant ou d'un autre enseignant (404)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.CoursArchiveException   cours archivé (409)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.VersionPerimeeException version qui n'est plus la dernière (409)
     */
    @Transactional
    public List<PageInseree> executer(Long idCours, Long idVersion) {
        cours.trouverPourModification(idCours, enseignant.idEnseignant())
                .orElseThrow(CoursIntrouvableException::new)
                .versionModifiable(idVersion);
        int nbValidees = pages.validerPositions(idVersion);
        if (nbValidees > 0) {
            cours.marquerModifie(idCours, LocalDateTime.now(horloge));
            journal.evenement("positions_validees",
                    Map.of("idCours", idCours, "idVersion", idVersion, "nbPages", nbValidees));
        }
        return pages.listerParVersion(idVersion);
    }
}

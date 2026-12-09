package fr.iutmontreuil.quizzard.features.cours.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.dto.InfosClassement;
import fr.iutmontreuil.quizzard.features.cours.application.dto.InsererPageClassementDto;
import fr.iutmontreuil.quizzard.features.cours.application.dto.PageClassementInseree;
import fr.iutmontreuil.quizzard.features.cours.application.port.CoursRepository;
import fr.iutmontreuil.quizzard.features.cours.application.port.InformationsClassement;
import fr.iutmontreuil.quizzard.features.cours.application.port.PageInsereeRepository;
import fr.iutmontreuil.quizzard.features.cours.domain.ClassementIntrouvableException;
import fr.iutmontreuil.quizzard.features.cours.domain.Cours;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursIntrouvableException;
import fr.iutmontreuil.quizzard.features.cours.domain.PageClassement;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionCours;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC11 « Intégrer le classement au cours ». Même emplacement, même verrou et même transaction que l'UC3 : le
 * décalage des rangs, la page et la date de modification du cours sont écrits ensemble, ou pas du tout. Le
 * classement n'est pas verrouillé : la page ne porte que son identifiant.
 */
@Service
public class InsererPageClassementUseCase {

    private final EnseignantConnecte enseignant;
    private final CoursRepository cours;
    private final PageInsereeRepository pages;
    private final InformationsClassement classements;
    private final JournalEvenements journal;
    private final Clock horloge;

    public InsererPageClassementUseCase(EnseignantConnecte enseignant, CoursRepository cours,
                                        PageInsereeRepository pages, InformationsClassement classements,
                                        JournalEvenements journal, Clock horloge) {
        this.enseignant = enseignant;
        this.cours = cours;
        this.pages = pages;
        this.classements = classements;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @throws CoursIntrouvableException                                                       cours inexistant ou d'un autre enseignant (404)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.CoursArchiveException           cours archivé (409)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.VersionPerimeeException         version périmée (409)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.EmplacementInvalideException    hors du cours (422)
     * @throws ClassementIntrouvableException                                                  classement inexistant ou d'un autre enseignant (404)
     */
    @Transactional
    public PageClassementInseree executer(InsererPageClassementDto dto) {
        Long idEnseignant = enseignant.idEnseignant();
        Cours leCours = cours.trouverPourModification(dto.idCours(), idEnseignant)
                .orElseThrow(CoursIntrouvableException::new);
        VersionCours version = leCours.versionModifiable(dto.idVersion());
        version.verifierEmplacement(dto.numeroPage(), dto.ordre(),
                pages.compterAuMemeEndroit(version.idVersion(), dto.numeroPage()));
        InfosClassement classement = classements.trouverDeLEnseignant(dto.idClassement(), idEnseignant)
                .orElseThrow(ClassementIntrouvableException::new);

        pages.decalerOrdres(version.idVersion(), dto.numeroPage(), dto.ordre());
        PageClassement page = pages.enregistrer(PageClassement.creer(version.idVersion(), dto.numeroPage(),
                dto.ordre(), dto.repereTexte(), classement.idClassement()));
        cours.marquerModifie(leCours.idCours(), LocalDateTime.now(horloge));

        journal.evenement("page_classement_inseree", Map.of("idCours", leCours.idCours(), "idVersion",
                version.idVersion(), "idPage", page.idPage(), "idClassement", classement.idClassement()));
        return new PageClassementInseree(page, classement, pages.listerParVersion(version.idVersion()));
    }
}

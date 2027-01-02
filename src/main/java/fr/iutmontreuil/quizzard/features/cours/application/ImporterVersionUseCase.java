package fr.iutmontreuil.quizzard.features.cours.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.dto.FichierTemporaire;
import fr.iutmontreuil.quizzard.features.cours.application.dto.ImporterVersionDto;
import fr.iutmontreuil.quizzard.features.cours.application.dto.VersionReappliquee;
import fr.iutmontreuil.quizzard.features.cours.application.port.AnalyseurPdf;
import fr.iutmontreuil.quizzard.features.cours.application.port.CoursRepository;
import fr.iutmontreuil.quizzard.features.cours.application.port.ExtracteurTextePdf;
import fr.iutmontreuil.quizzard.features.cours.application.port.LectureFichiersCours;
import fr.iutmontreuil.quizzard.features.cours.application.port.PageInsereeRepository;
import fr.iutmontreuil.quizzard.features.cours.application.port.QuizRepository;
import fr.iutmontreuil.quizzard.features.cours.application.port.StockageFichiers;
import fr.iutmontreuil.quizzard.features.cours.application.port.VersionCoursRepository;
import fr.iutmontreuil.quizzard.features.cours.domain.Cours;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursEnSeanceException;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursIntrouvableException;
import fr.iutmontreuil.quizzard.features.cours.domain.EtatProposition;
import fr.iutmontreuil.quizzard.features.cours.domain.FichierVersion;
import fr.iutmontreuil.quizzard.features.cours.domain.PageProposee;
import fr.iutmontreuil.quizzard.features.cours.domain.ReapplicationQuiz;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionImportee;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;
import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * UC6 « Réutiliser les quiz d'un cours modifié » : le nouveau PDF devient la version suivante du cours, où chaque page
 * insérée est reprise à une position proposée, que l'enseignant valide ensuite ({@link ValiderPositionsUseCase}).
 * <p>
 * Tout ou rien, comme l'UC2 : une seule transaction, dont l'annulation supprime le fichier rangé. Le contrôle du PDF et
 * la lecture des textes, longs, sont faits avant les verrous. Verrous, toujours dans cet ordre : le cours (bloque les
 * pages, UC3 et UC11), puis ses quiz (bloque le lancement, UC7, et l'édition d'une question, UC4).
 */
@Service
public class ImporterVersionUseCase {

    private final EnseignantConnecte enseignant;
    private final StockageFichiers stockage;
    private final AnalyseurPdf analyseur;
    private final ExtracteurTextePdf extracteur;
    private final LectureFichiersCours lecture;
    private final CoursRepository cours;
    private final QuizRepository quiz;
    private final VersionCoursRepository versions;
    private final PageInsereeRepository pages;
    private final JournalEvenements journal;
    private final Clock horloge;

    public ImporterVersionUseCase(EnseignantConnecte enseignant, StockageFichiers stockage, AnalyseurPdf analyseur,
                                  ExtracteurTextePdf extracteur, LectureFichiersCours lecture, CoursRepository cours,
                                  QuizRepository quiz, VersionCoursRepository versions, PageInsereeRepository pages,
                                  JournalEvenements journal, Clock horloge) {
        this.enseignant = enseignant;
        this.stockage = stockage;
        this.analyseur = analyseur;
        this.extracteur = extracteur;
        this.lecture = lecture;
        this.cours = cours;
        this.quiz = quiz;
        this.versions = versions;
        this.pages = pages;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.FichierVideException      fichier vide (422)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.FichierNonPdfException    pas un PDF (415)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.PdfIllisibleException     PDF illisible (422)
     * @throws CoursIntrouvableException                                                   cours inexistant ou d'un autre enseignant (404)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.CoursArchiveException     cours archivé (409)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.VersionIdentiqueException PDF de la version actuelle (409)
     * @throws fr.iutmontreuil.quizzard.features.cours.domain.VersionPerimeeException   autre import entre-temps (409)
     * @throws CoursEnSeanceException                                                      séance préparée ou en cours (409)
     * @throws StockageFichierException                                                    disque en panne (500)
     */
    @Transactional
    public VersionReappliquee executer(ImporterVersionDto dto) {
        Long idEnseignant = enseignant.idEnseignant();
        FichierTemporaire temporaire = stockage.ecrireTemporaire(dto.contenu());
        try {
            int nbPages = analyseur.analyser(temporaire.chemin());
            Long idVersionLue = cours.trouver(dto.idCours(), idEnseignant)
                    .orElseThrow(CoursIntrouvableException::new).derniereVersion().idVersion();
            List<String> textesAncien = cours.fichierDe(idVersionLue, dto.idCours())
                    .map(FichierVersion::cheminStockage)
                    .flatMap(lecture::fichierLisible)
                    .map(extracteur::textesDesPages)
                    .orElse(List.of());
            List<String> textesNouveau = extracteur.textesDesPages(temporaire.chemin());

            VersionImportee precedente = verrouillerEtVerifier(dto.idCours(), idEnseignant, idVersionLue,
                    temporaire.empreinte());
            List<PageProposee> proposees = ReapplicationQuiz.proposer(
                    pages.listerAReappliquer(precedente.idVersion()), textesAncien, textesNouveau, nbPages);

            String cheminStockage = "cours/" + UUID.randomUUID() + ".pdf";
            LocalDateTime maintenant = LocalDateTime.now(horloge).truncatedTo(ChronoUnit.MILLIS);
            VersionImportee nouvelle = VersionImportee.suivante(precedente, dto.nomFichier(), cheminStockage,
                    temporaire.tailleOctets(), nbPages, temporaire.empreinte(), maintenant);
            stockage.deplacer(temporaire, cheminStockage);
            VersionImportee version = versions.enregistrer(dto.idCours(), nouvelle);
            pages.enregistrerProposees(version.idVersion(), proposees);
            cours.marquerModifie(dto.idCours(), maintenant);

            tracer(dto.idCours(), version, proposees);
            return new VersionReappliquee(dto.idCours(), version, pages.listerParVersion(version.idVersion()));
        } finally {
            stockage.supprimer(temporaire.chemin());
        }
    }

    /** @return la dernière version, relue une fois le cours et ses quiz verrouillés */
    private VersionImportee verrouillerEtVerifier(Long idCours, Long idEnseignant, Long idVersionLue,
                                                  String empreinte) {
        Cours leCours = cours.trouverPourModification(idCours, idEnseignant)
                .orElseThrow(CoursIntrouvableException::new);
        quiz.verrouillerQuizDuCours(idCours);
        VersionImportee derniere = versions.derniere(idCours).orElseThrow();
        try {
            leCours.verifierNouvelleVersion(idVersionLue, derniere, empreinte);
            if (quiz.aUneSeanceOuverte(idCours)) {
                throw new CoursEnSeanceException();
            }
        } catch (ExceptionConflit e) {
            journal.regleRefusee("import_version_refuse", Map.of("idCours", idCours, "code", e.code()));
            throw e;
        }
        return derniere;
    }

    private void tracer(Long idCours, VersionImportee version, List<PageProposee> proposees) {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("cible", idCours);
        champs.put("idVersion", version.idVersion());
        champs.put("numero", version.numero());
        champs.put("nbPages", version.nbPages());
        champs.put("tailleOctets", version.tailleOctets());
        champs.put("nbPagesReprises", proposees.size());
        champs.put("nbAVerifier", proposees.stream().filter(p -> p.etat() == EtatProposition.A_VERIFIER).count());
        journal.actionSensible("version_importee", champs);
    }
}

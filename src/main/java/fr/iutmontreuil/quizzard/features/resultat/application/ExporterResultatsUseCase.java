package fr.iutmontreuil.quizzard.features.resultat.application;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.resultat.application.port.ResultatRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.ExportCsv;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatSession;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatsSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceConsultee;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC18, export CSV des résultats d'une séance terminée (E10, élément 5). Mêmes contrôles et même calcul que la
 * consultation (UC17) : les rangs, les points et les totaux du fichier sont ceux de E10. Aucun score n'est modifié.
 */
@Service
public class ExporterResultatsUseCase {

    private final ResultatRepository resultats;
    private final EnseignantConnecte enseignant;
    private final JournalEvenements journal;

    ExporterResultatsUseCase(ResultatRepository resultats, EnseignantConnecte enseignant, JournalEvenements journal) {
        this.resultats = resultats;
        this.enseignant = enseignant;
        this.journal = journal;
    }

    /**
     * Le fichier n'est rendu qu'une fois l'export journalisé : si le journal échoue, l'export échoue.
     *
     * <p>{@code REPEATABLE_READ} : la séance est lue en plusieurs requêtes, qui voient toutes le même état de la base.
     * Une correction (UC16) enregistrée au même moment ne peut pas donner un total différent de la somme des points.
     *
     * @throws SeanceIntrouvableException                                                    inconnue ou purgée (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException    autre enseignant (403)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.SeanceNonTermineeException pas clôturée (409)
     */
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public ExportCsv executer(Long idSession) {
        SeanceConsultee seance = resultats.trouverSeance(idSession).orElseThrow(SeanceIntrouvableException::new);
        seance.verifierConsultable(enseignant.idEnseignant());
        ResultatSession resultat = ResultatSession.calculer(seance, resultats.listerQuestions(idSession),
                resultats.listerParticipants(idSession), resultats.listerReponses(idSession));
        ExportCsv export = ExportCsv.de(new ResultatsSeance(seance, resultat));

        journal.actionSensible("resultats_exportes", Map.of(
                "cible", idSession,
                "estNote", seance.estNote(),
                "nbQuestions", resultat.questions().size(),
                "nbParticipants", resultat.participants().size(),
                "nbReponsesAExaminer", resultat.nbReponsesAExaminer()));
        return export;
    }
}

package fr.iutmontreuil.quizzard.features.resultat.application;

import java.util.Optional;

import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.resultat.application.port.QuestionACorrigerRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ReponseLibreRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.SeanceACorrigerRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.CorrectionQuestion;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionACorriger;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceACorriger;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;

/**
 * Contrôles communs aux trois routes de la correction (UC16) : séance existante, de l'enseignant et terminée, puis
 * question à réponse libre jouée dans la séance ; renvoie la question avec ses groupes de réponses.
 */
@Component
class AccesCorrection {

    private final SeanceACorrigerRepository seances;
    private final QuestionACorrigerRepository questions;
    private final ReponseLibreRepository reponses;

    AccesCorrection(SeanceACorrigerRepository seances, QuestionACorrigerRepository questions,
                    ReponseLibreRepository reponses) {
        this.seances = seances;
        this.questions = questions;
        this.reponses = reponses;
    }

    /** Pour enregistrer des décisions : la ligne de la séance reste verrouillée jusqu'à la fin de la transaction. */
    CorrectionQuestion pourCorrection(Long idSession, Long idQuestion, Long idEnseignant) {
        return charger(seances.trouverPourCorrection(idSession), idQuestion, idEnseignant);
    }

    /** Pour lire les groupes ou tester un motif, sans verrou. */
    CorrectionQuestion pourLecture(Long idSession, Long idQuestion, Long idEnseignant) {
        return charger(seances.trouverPourLecture(idSession), idQuestion, idEnseignant);
    }

    /**
     * @throws SeanceIntrouvableException                                                       séance inconnue (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException       autre enseignant (403)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.SeanceNonTermineeException    séance ouverte (409)
     * @throws QuestionIntrouvableException                                                     hors séance (404)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.QuestionNonLibreException     pas libre (422)
     */
    private CorrectionQuestion charger(Optional<SeanceACorriger> trouvee, Long idQuestion, Long idEnseignant) {
        SeanceACorriger seance = trouvee.orElseThrow(SeanceIntrouvableException::new);
        seance.verifierCorrigeable(idEnseignant);
        QuestionACorriger question = questions.trouver(seance.idSession(), idQuestion)
                .orElseThrow(QuestionIntrouvableException::new);
        question.verifierLibre();
        return new CorrectionQuestion(seance.idSession(), question,
                reponses.trouverGroupes(seance.idSession(), question.idQuestion()));
    }
}

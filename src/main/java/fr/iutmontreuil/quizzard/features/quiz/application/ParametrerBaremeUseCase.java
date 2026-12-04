package fr.iutmontreuil.quizzard.features.quiz.application;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ParametrerBaremeDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.QuestionParametree;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAParametrerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.BaremeInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAParametrer;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC13 « Paramétrer le barème d'une question » : retrouve la question de l'enseignant, vérifie qu'aucune séance du
 * quiz n'est en cours, fabrique le barème et la durée, les applique, les enregistre et trace l'événement. Tout ou
 * rien, dans une seule transaction, ligne du quiz verrouillée.
 * <p>
 * Le paramétrage n'est pas une action sensible : il est tracé dans les logs ({@code bareme_parametre}), pas dans
 * {@code journal_evenement}.
 */
@Service
public class ParametrerBaremeUseCase {

    private final QuestionAParametrerRepository questions;
    private final JournalEvenements journal;

    public ParametrerBaremeUseCase(QuestionAParametrerRepository questions, JournalEvenements journal) {
        this.questions = questions;
        this.journal = journal;
    }

    /**
     * @throws QuestionIntrouvableException question inexistante, archivée ou d'un autre enseignant (404)
     * @throws QuizEnSeanceException        une séance du quiz est en cours (409)
     * @throws BaremeInvalideException      points maximum hors bornes, ou points partiels sur une réponse libre (422)
     * @throws DureeInvalideException       durée hors bornes (422)
     */
    @Transactional
    public QuestionParametree executer(ParametrerBaremeDto dto) {
        QuestionAParametrer question = questions.trouverPourModification(dto.idQuestion(), dto.idEnseignant())
                .orElseThrow(QuestionIntrouvableException::new);
        question.verifierModifiable();

        Bareme bareme = Bareme.creer(dto.pointsMax(), dto.decroissanceTemps(), dto.pointsPartiels());
        DureeQuestion duree = DureeQuestion.de(dto.dureeSec());
        question.parametrer(bareme, duree);
        questions.enregistrerBareme(question);

        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("idQuestion", question.idQuestion());
        champs.put("pointsMax", bareme.pointsMax());
        champs.put("decroissanceTemps", bareme.decroissanceTemps());
        champs.put("pointsPartiels", bareme.pointsPartiels());
        champs.put("dureeSec", duree.secondes());
        journal.evenement("bareme_parametre", champs);
        return QuestionParametree.de(question);
    }
}

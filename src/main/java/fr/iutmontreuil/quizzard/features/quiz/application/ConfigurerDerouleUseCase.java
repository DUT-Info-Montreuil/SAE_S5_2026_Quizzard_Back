package fr.iutmontreuil.quizzard.features.quiz.application;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ConfigurerDerouleDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ConfigurerDerouleDto.EcransQuestion;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DerouleConfigure;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAConfigurerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.Deroule;
import fr.iutmontreuil.quizzard.features.quiz.domain.DerouleIncoherentException;
import fr.iutmontreuil.quizzard.features.quiz.domain.DerouleInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.EcransInvalidesException;
import fr.iutmontreuil.quizzard.features.quiz.domain.PassageQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAConfigurer;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.SequenceEcrans;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC14 « Configurer le déroulé du quiz » : retrouve le quiz de l'enseignant, vérifie qu'aucune séance n'est en cours,
 * fabrique le déroulé et les écrans de chaque question envoyée, les applique, les enregistre et trace l'événement.
 * Tout est contrôlé avant la première écriture, puis écrit dans une seule transaction, ligne du quiz verrouillée.
 * <p>
 * Le changement du mode noté est une action sensible ({@code mode_quiz_modifie} dans {@code journal_evenement}) : il
 * décide de la connexion des étudiants et de l'usage des résultats pour la note. Les autres réglages sont tracés dans
 * les logs seulement ({@code deroule_parametre}).
 */
@Service
public class ConfigurerDerouleUseCase {

    private final QuizAConfigurerRepository quizzes;
    private final JournalEvenements journal;

    public ConfigurerDerouleUseCase(QuizAConfigurerRepository quizzes, JournalEvenements journal) {
        this.quizzes = quizzes;
        this.journal = journal;
    }

    /**
     * @throws QuizIntrouvableException     quiz inexistant, archivé ou d'un autre enseignant (404)
     * @throws QuizEnSeanceException        une séance du quiz n'est pas terminée (409)
     * @throws DerouleInvalideException     délai de passage ou affichage du cours invalide (422)
     * @throws EcransInvalidesException     écrans d'une question invalides, question en double (422)
     * @throws QuestionIntrouvableException question absente du quiz ou archivée (404)
     * @throws DerouleIncoherentException   passage automatique trop court pour un dernier écran (422)
     */
    @Transactional
    public DerouleConfigure executer(ConfigurerDerouleDto dto) {
        QuizAConfigurer quiz = quizzes.trouverPourModification(dto.idQuiz(), dto.idEnseignant())
                .orElseThrow(QuizIntrouvableException::new);
        quiz.verifierModifiable();

        Deroule deroule = Deroule.creer(dto.estNote(),
                PassageQuestion.de(dto.passageAutomatique(), dto.delaiPassageAutoSec()), dto.affichageCours());
        Map<Long, SequenceEcrans> envoyees = sequences(dto.ecransParQuestion());
        boolean ancienModeNote = quiz.deroule().estNote();
        boolean modeModifie = quiz.configurer(deroule, envoyees);
        quizzes.enregistrerDeroule(quiz);

        tracer(quiz, envoyees, ancienModeNote, modeModifie);
        return new DerouleConfigure(quiz.idQuiz(), quiz.deroule(), envoyees, modeModifie, true);
    }

    /** Écrans de chaque question envoyée, contrôlés ; le champ fautif désigne la question dans la requête. */
    private static Map<Long, SequenceEcrans> sequences(List<EcransQuestion> ecransParQuestion) {
        Map<Long, SequenceEcrans> sequences = new LinkedHashMap<>();
        for (int i = 0; i < ecransParQuestion.size(); i++) {
            EcransQuestion ecrans = ecransParQuestion.get(i);
            String chemin = "ecransParQuestion[" + i + "]";
            if (ecrans == null || ecrans.idQuestion() == null) {
                throw new EcransInvalidesException(chemin + ".idQuestion", "Question absente.");
            }
            if (sequences.containsKey(ecrans.idQuestion())) {
                throw new EcransInvalidesException(chemin + ".idQuestion", "Question en double.");
            }
            try {
                sequences.put(ecrans.idQuestion(), SequenceEcrans.de(ecrans.ecrans()));
            } catch (EcransInvalidesException e) {
                throw e.sous(chemin);
            }
        }
        return sequences;
    }

    private void tracer(QuizAConfigurer quiz, Map<Long, SequenceEcrans> envoyees, boolean ancienModeNote,
                        boolean modeModifie) {
        Deroule deroule = quiz.deroule();
        if (modeModifie) {
            Map<String, Object> champs = new LinkedHashMap<>();
            champs.put("cible", quiz.idQuiz());
            champs.put("ancienMode", mode(ancienModeNote));
            champs.put("nouveauMode", mode(deroule.estNote()));
            journal.actionSensible("mode_quiz_modifie", champs);
        }
        Map<Long, Integer> ecransParQuestion = new LinkedHashMap<>();
        envoyees.forEach((idQuestion, sequence) -> ecransParQuestion.put(idQuestion, sequence.nombre()));
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("idQuiz", quiz.idQuiz());
        champs.put("passageAutomatique", deroule.passage().automatique());
        champs.put("delaiPassageAutoSec", deroule.passage().delaiSec());
        champs.put("affichageCours", deroule.affichageCours().name());
        champs.put("ecransParQuestion", ecransParQuestion);
        champs.put("questionsModifiees", quiz.sequencesModifiees().size());
        journal.evenement("deroule_parametre", champs);
    }

    private static String mode(boolean estNote) {
        return estNote ? "NOTE" : "NON_NOTE";
    }
}

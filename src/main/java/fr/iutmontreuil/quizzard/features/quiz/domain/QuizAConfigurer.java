package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Quiz vu par la configuration de son déroulé (UC14) : ses réglages, les écrans de chacune de ses questions non
 * archivées et la présence d'une séance non terminée.
 * <p>
 * Le mode noté est copié dans la séance à son lancement ({@code session_quiz.est_notee}) : le refuser pendant une
 * séance suffit pour que le mode d'une séance commencée ne change plus, et un changement entre deux séances ne
 * touche pas les séances passées.
 */
public class QuizAConfigurer {

    /** Temps laissé au dernier écran d'une question avant le passage automatique à la suivante. */
    public static final int MARGE_DERNIER_ECRAN_SEC = 3;

    private final Long idQuiz;
    private final boolean quizEnSeance;
    private Deroule deroule;
    private final Map<Long, SequenceEcrans> sequences;
    private final Map<Long, SequenceEcrans> modifiees = new LinkedHashMap<>();

    /**
     * @param quizEnSeance vrai si une séance du quiz est lancée et pas encore terminée
     * @param sequences    écrans enregistrés de chaque question non archivée du quiz, par identifiant de question
     *                     ({@link SequenceEcrans#VIDE} pour une question sans écran)
     */
    public QuizAConfigurer(Long idQuiz, boolean quizEnSeance, Deroule deroule, Map<Long, SequenceEcrans> sequences) {
        this.idQuiz = Objects.requireNonNull(idQuiz);
        this.quizEnSeance = quizEnSeance;
        this.deroule = Objects.requireNonNull(deroule);
        this.sequences = new TreeMap<>(sequences);
    }

    /**
     * Refuse la modification pendant une séance du quiz : ses écrans et son passage sont appliqués en direct.
     *
     * @throws QuizEnSeanceException si une séance du quiz n'est pas terminée
     */
    public void verifierModifiable() {
        if (quizEnSeance) {
            throw new QuizEnSeanceException();
        }
    }

    /** Vrai si aucune séance du quiz n'est en cours : E3 peut activer les éléments 14 à 17. */
    public boolean estModifiable() {
        return !quizEnSeance;
    }

    /**
     * Applique le déroulé et les écrans des questions envoyées ; les autres questions gardent les leurs. En passage
     * automatique, le délai doit dépasser d'au moins 3 s le dernier écran de chaque question, envoyée ou non.
     *
     * @param envoyees écrans des questions envoyées, par identifiant de question
     * @return vrai si le mode noté a changé
     * @throws QuestionIntrouvableException si une question n'appartient pas au quiz ou est archivée
     * @throws DerouleIncoherentException   si le passage automatique est trop court pour un dernier écran
     */
    public boolean configurer(Deroule nouveau, Map<Long, SequenceEcrans> envoyees) {
        Objects.requireNonNull(nouveau);
        for (Long idQuestion : envoyees.keySet()) {
            if (!sequences.containsKey(idQuestion)) {
                throw new QuestionIntrouvableException();
            }
        }
        if (nouveau.passage().automatique()) {
            Map<Long, SequenceEcrans> apres = new TreeMap<>(sequences);
            apres.putAll(envoyees);
            int minimum = apres.values().stream()
                    .mapToInt(SequenceEcrans::dernierDelaiSec)
                    .max()
                    .orElse(0) + MARGE_DERNIER_ECRAN_SEC;
            if (Objects.requireNonNullElse(nouveau.passage().delaiSec(), 0) < minimum) {
                throw new DerouleIncoherentException(minimum);
            }
        }
        boolean modeModifie = deroule.estNote() != nouveau.estNote();
        deroule = nouveau;
        modifiees.clear();
        envoyees.forEach((idQuestion, sequence) -> {
            if (!sequence.equals(sequences.get(idQuestion))) {
                modifiees.put(idQuestion, sequence);
            }
            sequences.put(idQuestion, sequence);
        });
        return modeModifie;
    }

    public Long idQuiz() {
        return idQuiz;
    }

    public Deroule deroule() {
        return deroule;
    }

    /** Écrans de chaque question non archivée du quiz, par identifiant croissant. */
    public Map<Long, SequenceEcrans> sequences() {
        return Collections.unmodifiableMap(sequences);
    }

    /** Écrans qui ont changé depuis la lecture : seuls ceux-là sont réécrits en base. */
    public Map<Long, SequenceEcrans> sequencesModifiees() {
        return Collections.unmodifiableMap(modifiees);
    }
}

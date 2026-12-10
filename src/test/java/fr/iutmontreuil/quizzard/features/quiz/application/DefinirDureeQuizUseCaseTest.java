package fr.iutmontreuil.quizzard.features.quiz.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.DefinirDureeQuizDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DureesQuiz;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DureesQuiz.DureeDeQuestion;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAMinuterRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuiz;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter.QuestionMinutee;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC5 avec des doublures en mémoire : écriture, lecture, et chaque ligne métier du tableau des cas d'erreur. */
class DefinirDureeQuizUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long LIBRE = 1L;
    private static final Long EN_SEANCE = 2L;

    /** Quiz de l'enseignant {@link #ENSEIGNANT}, par identifiant. */
    private final Map<Long, QuizAMinuter> quizzes = new HashMap<>();
    private final List<Long> enregistres = new ArrayList<>();
    private final List<String> evenements = new ArrayList<>();
    private final List<Map<String, Object>> champsEvenements = new ArrayList<>();
    private DefinirDureeQuizUseCase definir;
    private LireDureeQuizUseCase lire;

    @BeforeEach
    void preparer() {
        List<QuestionMinutee> questions = List.of(new QuestionMinutee(11L, DureeQuestion.de(null)),
                new QuestionMinutee(12L, DureeQuestion.de(45)));
        quizzes.put(LIBRE, new QuizAMinuter(LIBRE, false, new DureeQuiz(20), questions));
        quizzes.put(EN_SEANCE, new QuizAMinuter(EN_SEANCE, true, new DureeQuiz(20), questions));
        Quizzes depot = new Quizzes();
        definir = new DefinirDureeQuizUseCase(depot, new Journal());
        lire = new LireDureeQuizUseCase(depot);
    }

    private DureesQuiz definir(Long idQuiz, Long idEnseignant, int dureeSec) {
        return definir.executer(new DefinirDureeQuizDto(idQuiz, idEnseignant, dureeSec));
    }

    @Test
    void la_duree_est_enregistree_tracee_et_renvoyee_avec_les_durees_effectives() {
        DureesQuiz resultat = definir(LIBRE, ENSEIGNANT, 30);

        assertThat(resultat.dureeParDefautSec()).isEqualTo(30);
        assertThat(resultat.modifiable()).isTrue();
        assertThat(resultat.questions()).containsExactly(new DureeDeQuestion(11L, null, 30),
                new DureeDeQuestion(12L, 45, 45));
        assertThat(enregistres).containsExactly(LIBRE);
        assertThat(evenements).containsExactly("duree_quiz_definie");
        assertThat(champsEvenements.getFirst()).containsEntry("idQuiz", LIBRE)
                .containsEntry("dureeParDefautSec", 30).containsEntry("modifiee", true)
                .containsEntry("questionsConcernees", 1L);
    }

    @Test
    void la_meme_duree_n_ecrit_rien_mais_reste_tracee() {
        DureesQuiz resultat = definir(LIBRE, ENSEIGNANT, 20);

        assertThat(resultat.dureeParDefautSec()).isEqualTo(20);
        assertThat(enregistres).isEmpty();
        assertThat(champsEvenements.getFirst()).containsEntry("modifiee", false);
    }

    @Test
    void un_quiz_inconnu_ou_d_un_autre_enseignant_est_introuvable() {
        assertThatThrownBy(() -> definir(99L, ENSEIGNANT, 30)).isInstanceOf(QuizIntrouvableException.class);
        assertThatThrownBy(() -> definir(LIBRE, 8L, 30)).isInstanceOf(QuizIntrouvableException.class);
        assertThatThrownBy(() -> lire.executer(LIBRE, 8L)).isInstanceOf(QuizIntrouvableException.class);
        assertThat(enregistres).isEmpty();
    }

    @Test
    void un_quiz_en_seance_refuse_la_nouvelle_duree() {
        assertThatThrownBy(() -> definir(EN_SEANCE, ENSEIGNANT, 30)).isInstanceOf(QuizEnSeanceException.class);
        assertThat(enregistres).isEmpty();
        assertThat(evenements).isEmpty();
    }

    @Test
    void une_duree_hors_bornes_est_refusee_sans_rien_enregistrer() {
        assertThatThrownBy(() -> definir(LIBRE, ENSEIGNANT, 601))
                .isInstanceOfSatisfying(DureeInvalideException.class,
                        e -> assertThat(e.champ()).isEqualTo("dureeParDefautSec"));
        assertThat(enregistres).isEmpty();
        assertThat(evenements).isEmpty();
    }

    @Test
    void la_lecture_renvoie_les_durees_et_un_quiz_en_seance_n_est_pas_modifiable() {
        DureesQuiz libre = lire.executer(LIBRE, ENSEIGNANT);
        DureesQuiz enSeance = lire.executer(EN_SEANCE, ENSEIGNANT);

        assertThat(libre.dureeParDefautSec()).isEqualTo(20);
        assertThat(libre.questions()).containsExactly(new DureeDeQuestion(11L, null, 20),
                new DureeDeQuestion(12L, 45, 45));
        assertThat(libre.modifiable()).isTrue();
        assertThat(enSeance.modifiable()).isFalse();
        assertThat(evenements).isEmpty();
    }

    private final class Quizzes implements QuizAMinuterRepository {

        @Override
        public Optional<QuizAMinuter> trouver(Long idQuiz, Long idEnseignant) {
            return ENSEIGNANT.equals(idEnseignant) ? Optional.ofNullable(quizzes.get(idQuiz)) : Optional.empty();
        }

        @Override
        public Optional<QuizAMinuter> trouverPourModification(Long idQuiz, Long idEnseignant) {
            return trouver(idQuiz, idEnseignant);
        }

        @Override
        public void enregistrerDureeParDefaut(QuizAMinuter quiz) {
            enregistres.add(quiz.idQuiz());
        }
    }

    private final class Journal implements JournalEvenements {

        @Override
        public void evenement(String nom, Map<String, Object> champs) {
            evenements.add(nom);
            champsEvenements.add(champs);
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
            evenements.add(nom);
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            throw new AssertionError("la définition de la durée n'est pas une action sensible");
        }
    }
}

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
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC13 avec des doublures en mémoire : scénario nominal et chaque ligne métier du tableau des cas d'erreur. */
class ParametrerBaremeUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long QCM = 1L;
    private static final Long LIBRE = 2L;
    private static final Long EN_SEANCE = 3L;

    /** Questions de l'enseignant {@link #ENSEIGNANT}, par identifiant. */
    private final Map<Long, QuestionAParametrer> questions = new HashMap<>();
    private final List<Long> enregistrees = new ArrayList<>();
    private final List<String> evenements = new ArrayList<>();
    private final List<Map<String, Object>> champsEvenements = new ArrayList<>();
    private ParametrerBaremeUseCase useCase;

    @BeforeEach
    void preparer() {
        Bareme parDefaut = new Bareme(1000, true, false);
        questions.put(QCM, new QuestionAParametrer(QCM, 10L, TypeQuestion.QCM, false, 20, parDefaut,
                DureeQuestion.de(null)));
        questions.put(LIBRE, new QuestionAParametrer(LIBRE, 10L, TypeQuestion.REPONSE_LIBRE, false, 20, parDefaut,
                DureeQuestion.de(null)));
        questions.put(EN_SEANCE, new QuestionAParametrer(EN_SEANCE, 11L, TypeQuestion.QCM, true, 20, parDefaut,
                DureeQuestion.de(null)));
        useCase = new ParametrerBaremeUseCase(new Questions(), new Journal());
    }

    private QuestionParametree parametrer(Long idQuestion, Long idEnseignant, int pointsMax, boolean partiels,
                                          Integer dureeSec) {
        return useCase.executer(new ParametrerBaremeDto(idQuestion, idEnseignant, pointsMax, true, partiels,
                dureeSec));
    }

    @Test
    void le_bareme_et_la_duree_sont_enregistres_et_traces() {
        QuestionParametree resultat = parametrer(QCM, ENSEIGNANT, 1500, true, 30);

        assertThat(resultat.bareme()).isEqualTo(new Bareme(1500, true, true));
        assertThat(resultat.dureeSec()).isEqualTo(30);
        assertThat(resultat.dureeEffectiveSec()).isEqualTo(30);
        assertThat(enregistrees).containsExactly(QCM);
        assertThat(evenements).containsExactly("bareme_parametre");
        assertThat(champsEvenements.getFirst()).containsEntry("idQuestion", QCM).containsEntry("pointsMax", 1500)
                .containsEntry("dureeSec", 30);
    }

    @Test
    void sans_duree_la_question_reprend_celle_du_quiz() {
        QuestionParametree resultat = parametrer(QCM, ENSEIGNANT, 1000, false, null);

        assertThat(resultat.dureeSec()).isNull();
        assertThat(resultat.dureeEffectiveSec()).isEqualTo(20);
        assertThat(champsEvenements.getFirst()).containsEntry("dureeSec", null);
    }

    @Test
    void une_question_inconnue_ou_d_un_autre_enseignant_est_introuvable() {
        assertThatThrownBy(() -> parametrer(99L, ENSEIGNANT, 1000, false, null))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThatThrownBy(() -> parametrer(QCM, 8L, 1000, false, null))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThat(enregistrees).isEmpty();
    }

    @Test
    void un_quiz_en_seance_refuse_le_parametrage() {
        assertThatThrownBy(() -> parametrer(EN_SEANCE, ENSEIGNANT, 1000, false, null))
                .isInstanceOf(QuizEnSeanceException.class);
        assertThat(enregistrees).isEmpty();
        assertThat(evenements).isEmpty();
    }

    @Test
    void des_points_maximum_hors_bornes_sont_refuses_sans_rien_enregistrer() {
        assertThatThrownBy(() -> parametrer(QCM, ENSEIGNANT, 2001, false, null))
                .isInstanceOf(BaremeInvalideException.class);
        assertThat(enregistrees).isEmpty();
    }

    @Test
    void une_duree_hors_bornes_est_refusee_sans_rien_enregistrer() {
        assertThatThrownBy(() -> parametrer(QCM, ENSEIGNANT, 1000, false, 5))
                .isInstanceOf(DureeInvalideException.class);
        assertThat(enregistrees).isEmpty();
    }

    @Test
    void des_points_partiels_sur_une_reponse_libre_sont_refuses() {
        assertThatThrownBy(() -> parametrer(LIBRE, ENSEIGNANT, 1000, true, null))
                .isInstanceOfSatisfying(BaremeInvalideException.class,
                        e -> assertThat(e.champ()).isEqualTo("pointsPartiels"));
        assertThat(enregistrees).isEmpty();
    }

    private final class Questions implements QuestionAParametrerRepository {

        @Override
        public Optional<QuestionAParametrer> trouver(Long idQuestion, Long idEnseignant) {
            throw new AssertionError("le paramétrage lit la question avec verrou");
        }

        @Override
        public Optional<QuestionAParametrer> trouverPourModification(Long idQuestion, Long idEnseignant) {
            return ENSEIGNANT.equals(idEnseignant) ? Optional.ofNullable(questions.get(idQuestion)) : Optional.empty();
        }

        @Override
        public void enregistrerBareme(QuestionAParametrer question) {
            enregistrees.add(question.idQuestion());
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
            throw new AssertionError("le paramétrage du barème n'est pas une action sensible");
        }
    }
}

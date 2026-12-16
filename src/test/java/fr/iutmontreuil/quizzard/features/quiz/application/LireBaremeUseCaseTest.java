package fr.iutmontreuil.quizzard.features.quiz.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.QuestionParametree;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAParametrerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.DureeQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAParametrer;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;

/** Lecture du barème (UC13) avec une doublure en mémoire : jamais de verrou, jamais d'écriture. */
class LireBaremeUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long QCM = 1L;
    private static final Long EN_SEANCE = 3L;

    private final Map<Long, QuestionAParametrer> questions = new HashMap<>();
    private LireBaremeUseCase useCase;

    @BeforeEach
    void preparer() {
        questions.put(QCM, new QuestionAParametrer(QCM, 10L, TypeQuestion.QCM, false, 20,
                new Bareme(1500, false, true), DureeQuestion.de(30)));
        questions.put(EN_SEANCE, new QuestionAParametrer(EN_SEANCE, 11L, TypeQuestion.QCM, true, 25,
                new Bareme(1000, true, false), DureeQuestion.de(null)));
        useCase = new LireBaremeUseCase(new Questions());
    }

    @Test
    void le_bareme_actuel_est_renvoye_pour_remplir_le_formulaire() {
        QuestionParametree resultat = useCase.executer(QCM, ENSEIGNANT);

        assertThat(resultat.idQuestion()).isEqualTo(QCM);
        assertThat(resultat.bareme()).isEqualTo(new Bareme(1500, false, true));
        assertThat(resultat.dureeSec()).isEqualTo(30);
        assertThat(resultat.dureeEffectiveSec()).isEqualTo(30);
        assertThat(resultat.modifiable()).isTrue();
    }

    @Test
    void un_quiz_en_seance_se_lit_mais_n_est_pas_modifiable() {
        QuestionParametree resultat = useCase.executer(EN_SEANCE, ENSEIGNANT);

        assertThat(resultat.dureeSec()).isNull();
        assertThat(resultat.dureeEffectiveSec()).isEqualTo(25);
        assertThat(resultat.modifiable()).isFalse();
    }

    @Test
    void une_question_inconnue_ou_d_un_autre_enseignant_est_introuvable() {
        assertThatThrownBy(() -> useCase.executer(99L, ENSEIGNANT))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThatThrownBy(() -> useCase.executer(QCM, 8L))
                .isInstanceOf(QuestionIntrouvableException.class);
    }

    private final class Questions implements QuestionAParametrerRepository {

        @Override
        public Optional<QuestionAParametrer> trouver(Long idQuestion, Long idEnseignant) {
            return ENSEIGNANT.equals(idEnseignant) ? Optional.ofNullable(questions.get(idQuestion)) : Optional.empty();
        }

        @Override
        public Optional<QuestionAParametrer> trouverPourModification(Long idQuestion, Long idEnseignant) {
            throw new AssertionError("la lecture ne verrouille pas le quiz");
        }

        @Override
        public void enregistrerBareme(QuestionAParametrer question) {
            throw new AssertionError("la lecture n'écrit rien");
        }
    }
}

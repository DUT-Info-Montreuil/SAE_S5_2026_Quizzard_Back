package fr.iutmontreuil.quizzard.features.quiz.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAArchiverRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAArchiver;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** Archivage d'une question avec des doublures en mémoire : scénario nominal et chaque cas d'erreur. */
class ArchiverQuestionUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long JOUEE = 1L;
    private static final Long EN_SEANCE = 2L;
    private static final Instant MAINTENANT = Instant.parse("2026-12-09T10:00:00Z");

    /** Questions non archivées de l'enseignant {@link #ENSEIGNANT}, par identifiant. */
    private final Map<Long, QuestionAArchiver> questions = new HashMap<>();
    private final List<Long> archivees = new ArrayList<>();
    private final List<LocalDateTime> dates = new ArrayList<>();
    private final List<String> evenements = new ArrayList<>();
    private final List<Map<String, Object>> champsEvenements = new ArrayList<>();
    private ArchiverQuestionUseCase useCase;

    @BeforeEach
    void preparer() {
        questions.put(JOUEE, new QuestionAArchiver(JOUEE, 10L, 100L, false, true));
        questions.put(EN_SEANCE, new QuestionAArchiver(EN_SEANCE, 11L, 100L, true, false));
        useCase = new ArchiverQuestionUseCase(new Questions(), new Journal(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    @Test
    void une_question_verrouillee_est_archivee_et_l_archivage_journalise_sans_donnee_personnelle() {
        useCase.executer(JOUEE, ENSEIGNANT);

        assertThat(archivees).containsExactly(JOUEE);
        assertThat(dates).containsExactly(LocalDateTime.of(2026, 12, 9, 10, 0));
        assertThat(evenements).containsExactly("question_archivee");
        assertThat(champsEvenements.getFirst())
                .containsEntry("cible", "question 1")
                .containsEntry("idQuiz", 10L)
                .containsEntry("idCours", 100L)
                .containsEntry("verrouillee", true)
                .containsEntry("pagesRetirees", 1);
    }

    @Test
    void une_question_inconnue_deja_archivee_ou_d_un_autre_enseignant_est_introuvable() {
        assertThatThrownBy(() -> useCase.executer(99L, ENSEIGNANT))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThatThrownBy(() -> useCase.executer(JOUEE, 8L))
                .isInstanceOf(QuestionIntrouvableException.class);
        useCase.executer(JOUEE, ENSEIGNANT);
        assertThatThrownBy(() -> useCase.executer(JOUEE, ENSEIGNANT))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThat(archivees).containsExactly(JOUEE);
    }

    @Test
    void un_quiz_en_seance_refuse_l_archivage_sans_rien_ecrire() {
        assertThatThrownBy(() -> useCase.executer(EN_SEANCE, ENSEIGNANT))
                .isInstanceOf(QuizEnSeanceException.class);
        assertThat(archivees).isEmpty();
        assertThat(evenements).isEmpty();
    }

    /** Dépôt en mémoire : une question archivée n'est plus trouvée, comme en base. */
    private class Questions implements QuestionAArchiverRepository {

        @Override
        public Optional<QuestionAArchiver> trouverPourArchivage(Long idQuestion, Long idEnseignant) {
            if (!ENSEIGNANT.equals(idEnseignant) || archivees.contains(idQuestion)) {
                return Optional.empty();
            }
            return Optional.ofNullable(questions.get(idQuestion));
        }

        @Override
        public int archiver(QuestionAArchiver question, LocalDateTime maintenant) {
            archivees.add(question.idQuestion());
            dates.add(maintenant);
            return 1;
        }
    }

    private class Journal implements JournalEvenements {

        @Override
        public void evenement(String nom, Map<String, Object> champs) {
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            evenements.add(nom);
            champsEvenements.add(champs);
        }
    }
}

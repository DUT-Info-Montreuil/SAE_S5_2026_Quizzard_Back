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

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ConfigurerDerouleDto;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ConfigurerDerouleDto.EcransQuestion;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DerouleConfigure;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAConfigurerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.AffichageCours;
import fr.iutmontreuil.quizzard.features.quiz.domain.Deroule;
import fr.iutmontreuil.quizzard.features.quiz.domain.DerouleIncoherentException;
import fr.iutmontreuil.quizzard.features.quiz.domain.DerouleInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.EcranSaisi;
import fr.iutmontreuil.quizzard.features.quiz.domain.EcransInvalidesException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAConfigurer;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.SequenceEcrans;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeEcran;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC14 avec des doublures en mémoire : scénario nominal et chaque ligne métier du tableau des cas d'erreur. */
class ConfigurerDerouleUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long QUIZ = 10L;
    private static final Long EN_SEANCE = 11L;

    /** Quiz de l'enseignant {@link #ENSEIGNANT}, par identifiant. */
    private final Map<Long, QuizAConfigurer> quizzes = new HashMap<>();
    private final List<Long> enregistres = new ArrayList<>();
    private final List<String> evenements = new ArrayList<>();
    private final List<String> actionsSensibles = new ArrayList<>();
    private final List<Map<String, Object>> champsActions = new ArrayList<>();
    private ConfigurerDerouleUseCase useCase;

    @BeforeEach
    void preparer() {
        quizzes.put(QUIZ, new QuizAConfigurer(QUIZ, false, Deroule.PAR_DEFAUT,
                Map.of(1L, SequenceEcrans.PAR_DEFAUT, 2L, SequenceEcrans.VIDE)));
        quizzes.put(EN_SEANCE, new QuizAConfigurer(EN_SEANCE, true, Deroule.PAR_DEFAUT,
                Map.of(3L, SequenceEcrans.PAR_DEFAUT)));
        useCase = new ConfigurerDerouleUseCase(new Quizzes(), new Journal());
    }

    private static ConfigurerDerouleDto dto(Long idQuiz, Long idEnseignant, boolean estNote, boolean automatique,
                                            Integer delai, String affichage, List<EcransQuestion> ecrans) {
        return new ConfigurerDerouleDto(idQuiz, idEnseignant, estNote, automatique, delai, affichage, ecrans);
    }

    private static EcransQuestion ecrans(Long idQuestion, EcranSaisi... ecrans) {
        return new EcransQuestion(idQuestion, List.of(ecrans));
    }

    @Test
    void le_deroule_et_les_ecrans_envoyes_sont_enregistres_et_traces() {
        DerouleConfigure resultat = useCase.executer(dto(QUIZ, ENSEIGNANT, false, true, 15, "AUSSI_ETUDIANTS",
                List.of(ecrans(2L, new EcranSaisi("CLASSEMENT", 1, 5, Map.of("nbLignes", 8))))));

        assertThat(resultat.deroule().passage().delaiSec()).isEqualTo(15);
        assertThat(resultat.deroule().affichageCours()).isEqualTo(AffichageCours.AUSSI_ETUDIANTS);
        assertThat(resultat.ecransParQuestion()).containsOnlyKeys(2L);
        assertThat(resultat.ecransParQuestion().get(2L).ecrans().getFirst().type()).isEqualTo(TypeEcran.CLASSEMENT);
        assertThat(resultat.modeModifie()).isFalse();
        assertThat(resultat.modifiable()).isTrue();
        assertThat(enregistres).containsExactly(QUIZ);
        assertThat(quizzes.get(QUIZ).sequencesModifiees()).containsOnlyKeys(2L);
        assertThat(evenements).containsExactly("deroule_parametre");
        assertThat(actionsSensibles).as("mode inchangé : pas d'action sensible").isEmpty();
    }

    @Test
    void le_changement_de_mode_est_une_action_sensible_mais_pas_un_renvoi_des_memes_valeurs() {
        DerouleConfigure resultat = useCase.executer(dto(QUIZ, ENSEIGNANT, true, false, null, "PROJETE_SEUL",
                null));

        assertThat(resultat.modeModifie()).isTrue();
        assertThat(actionsSensibles).containsExactly("mode_quiz_modifie");
        assertThat(champsActions.getFirst()).containsEntry("cible", QUIZ).containsEntry("ancienMode", "NON_NOTE")
                .containsEntry("nouveauMode", "NOTE");

        DerouleConfigure renvoi = useCase.executer(dto(QUIZ, ENSEIGNANT, true, false, null, "PROJETE_SEUL",
                null));
        assertThat(renvoi.modeModifie()).isFalse();
        assertThat(actionsSensibles).hasSize(1);
    }

    @Test
    void un_quiz_inconnu_ou_d_un_autre_enseignant_est_introuvable() {
        assertThatThrownBy(() -> useCase.executer(dto(99L, ENSEIGNANT, false, false, null, "PROJETE_SEUL", null)))
                .isInstanceOf(QuizIntrouvableException.class);
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, 8L, false, false, null, "PROJETE_SEUL", null)))
                .isInstanceOf(QuizIntrouvableException.class);
        assertThat(enregistres).isEmpty();
    }

    @Test
    void un_quiz_en_seance_refuse_la_configuration() {
        assertThatThrownBy(() -> useCase.executer(dto(EN_SEANCE, ENSEIGNANT, true, false, null, "PROJETE_SEUL",
                null))).isInstanceOf(QuizEnSeanceException.class);
        assertThat(enregistres).isEmpty();
        assertThat(evenements).isEmpty();
    }

    @Test
    void un_delai_ou_un_affichage_invalide_est_refuse_sans_rien_enregistrer() {
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, ENSEIGNANT, false, true, null, "PROJETE_SEUL", null)))
                .isInstanceOf(DerouleInvalideException.class);
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, ENSEIGNANT, false, false, null, "TELEPHONES", null)))
                .isInstanceOf(DerouleInvalideException.class);
        assertThat(enregistres).isEmpty();
    }

    @Test
    void le_champ_d_un_ecran_invalide_designe_la_question_dans_la_requete() {
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, ENSEIGNANT, false, false, null, "PROJETE_SEUL",
                List.of(ecrans(1L), ecrans(2L, new EcranSaisi("BONNE_REPONSE", 1, 0, null),
                        new EcranSaisi("REPARTITION", 2, 45, null))))))
                .isInstanceOfSatisfying(EcransInvalidesException.class, e -> assertThat(e.champ())
                        .isEqualTo("ecransParQuestion[1].ecrans[1].delaiApresClotureSec"));
        assertThat(enregistres).isEmpty();
    }

    @Test
    void une_question_en_double_dans_la_requete_est_refusee() {
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, ENSEIGNANT, false, false, null, "PROJETE_SEUL",
                List.of(ecrans(1L), ecrans(1L)))))
                .isInstanceOfSatisfying(EcransInvalidesException.class,
                        e -> assertThat(e.champ()).isEqualTo("ecransParQuestion[1].idQuestion"));
    }

    @Test
    void une_question_d_un_autre_quiz_est_introuvable() {
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, ENSEIGNANT, false, false, null, "PROJETE_SEUL",
                List.of(ecrans(3L)))))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThat(enregistres).isEmpty();
    }

    @Test
    void un_passage_automatique_trop_court_pour_le_dernier_ecran_est_refuse() {
        assertThatThrownBy(() -> useCase.executer(dto(QUIZ, ENSEIGNANT, false, true, 5, "PROJETE_SEUL", null)))
                .isInstanceOfSatisfying(DerouleIncoherentException.class,
                        e -> assertThat(e.minimumSec()).isEqualTo(6));
        assertThat(enregistres).isEmpty();
    }

    @Test
    void la_lecture_renvoie_toutes_les_questions_et_l_etat_modifiable() {
        LireDerouleUseCase lire = new LireDerouleUseCase(new Quizzes());

        DerouleConfigure enSeance = lire.executer(EN_SEANCE, ENSEIGNANT);
        DerouleConfigure libre = lire.executer(QUIZ, ENSEIGNANT);

        assertThat(enSeance.modifiable()).isFalse();
        assertThat(libre.modifiable()).isTrue();
        assertThat(libre.ecransParQuestion()).containsOnlyKeys(1L, 2L);
        assertThatThrownBy(() -> lire.executer(QUIZ, 8L)).isInstanceOf(QuizIntrouvableException.class);
    }

    private final class Quizzes implements QuizAConfigurerRepository {

        @Override
        public Optional<QuizAConfigurer> trouver(Long idQuiz, Long idEnseignant) {
            return trouverPourModification(idQuiz, idEnseignant);
        }

        @Override
        public Optional<QuizAConfigurer> trouverPourModification(Long idQuiz, Long idEnseignant) {
            return ENSEIGNANT.equals(idEnseignant) ? Optional.ofNullable(quizzes.get(idQuiz)) : Optional.empty();
        }

        @Override
        public void enregistrerDeroule(QuizAConfigurer quiz) {
            enregistres.add(quiz.idQuiz());
        }
    }

    private final class Journal implements JournalEvenements {

        @Override
        public void evenement(String nom, Map<String, Object> champs) {
            evenements.add(nom);
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
            evenements.add(nom);
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            actionsSensibles.add(nom);
            champsActions.add(champs);
        }
    }
}

package fr.iutmontreuil.quizzard.features.resultat.application;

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

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrectionEnregistree;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrigerReponsesDto;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.ScoreModifie;
import fr.iutmontreuil.quizzard.features.resultat.application.port.CorrectionRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ParticipantScoreRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.QuestionACorrigerRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ReponseLibreRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.SeanceACorrigerRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.Correction;
import fr.iutmontreuil.quizzard.features.resultat.domain.Decision;
import fr.iutmontreuil.quizzard.features.resultat.domain.DecisionGroupe;
import fr.iutmontreuil.quizzard.features.resultat.domain.GroupeInconnuException;
import fr.iutmontreuil.quizzard.features.resultat.domain.GroupeReponses;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionACorriger;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionNonLibreException;
import fr.iutmontreuil.quizzard.features.resultat.domain.ReponseACorriger;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceACorriger;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceNonTermineeException;
import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC16 avec des doublures en mémoire : ordre des appels, écritures et chaque ligne métier des cas d'erreur. */
class CorrigerReponsesLibresUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long SEANCE = 1L;
    private static final Long EN_COURS = 2L;
    private static final Long LIBRE = 10L;
    private static final Long QCM = 11L;
    private static final Instant INSTANT = Instant.parse("2026-12-03T10:00:00Z");

    private final List<String> appels = new ArrayList<>();
    private final Map<Long, SeanceACorriger> seances = new HashMap<>();
    private final Map<Long, QuestionACorriger> questions = new HashMap<>();
    private final List<Correction> correctionsEnregistrees = new ArrayList<>();
    private final List<ReponseACorriger> reponsesEcrites = new ArrayList<>();
    private final List<Map<String, Object>> actionsSensibles = new ArrayList<>();
    private CorrigerReponsesLibresUseCase useCase;

    @BeforeEach
    void preparer() {
        seances.put(SEANCE, new SeanceACorriger(SEANCE, ENSEIGNANT, EtatSession.CLOTUREE));
        seances.put(EN_COURS, new SeanceACorriger(EN_COURS, ENSEIGNANT, EtatSession.EN_COURS));
        Bareme bareme = new Bareme(1000, true, false);
        questions.put(LIBRE, new QuestionACorriger(LIBRE, TypeQuestion.REPONSE_LIBRE, "?", bareme, 30, List.of()));
        questions.put(QCM, new QuestionACorriger(QCM, TypeQuestion.QCM, "?", bareme, 30, List.of()));

        AccesCorrection acces = new AccesCorrection(new Seances(), new Questions(), new Reponses());
        useCase = new CorrigerReponsesLibresUseCase(acces, new Reponses(), new Corrections(), new Scores(),
                new Journal(), Clock.fixed(INSTANT, ZoneOffset.UTC));
    }

    private CorrectionEnregistree corriger(Long idSession, Long idQuestion, Long idEnseignant,
                                           DecisionGroupe... decisions) {
        return useCase.executer(new CorrigerReponsesDto(idSession, idQuestion, idEnseignant, List.of(decisions)));
    }

    @Test
    void les_decisions_sont_enregistrees_puis_les_reponses_puis_les_scores_puis_la_trace() {
        CorrectionEnregistree resultat = corriger(SEANCE, LIBRE, ENSEIGNANT,
                new DecisionGroupe("annuaire ldap", Decision.VALIDEE));

        assertThat(appels).containsExactly("verrouSeance", "question", "groupes", "corrections", "reponses",
                "scores", "journal");
        assertThat(resultat.nbGroupesCorriges()).isEqualTo(1);
        assertThat(resultat.nbReponsesModifiees()).isEqualTo(1);
        assertThat(resultat.resteAExaminer()).isZero();
        assertThat(resultat.scoresModifies()).extracting(ScoreModifie::nouveauScore).containsExactly(800);

        assertThat(correctionsEnregistrees).singleElement().satisfies(c -> {
            assertThat(c.dateDecision()).isEqualTo(LocalDateTime.ofInstant(INSTANT, ZoneOffset.UTC));
            assertThat(c.idEnseignant()).isEqualTo(ENSEIGNANT);
        });
        assertThat(reponsesEcrites).singleElement().satisfies(r -> {
            assertThat(r.pointsFinaux()).isEqualTo(800);
            assertThat(r.statut()).isEqualTo(StatutCorrection.VALIDEE);
            assertThat(r.idCorrection()).isEqualTo(500L);
        });
    }

    @Test
    void la_correction_est_une_action_sensible_sans_texte_ni_pseudonyme() {
        corriger(SEANCE, LIBRE, ENSEIGNANT, new DecisionGroupe("annuaire ldap", Decision.VALIDEE),
                new DecisionGroupe("ldap", Decision.REFUSEE));

        assertThat(actionsSensibles).singleElement().satisfies(champs -> {
            assertThat(champs).containsEntry("cible", SEANCE).containsEntry("idQuestion", LIBRE)
                    .containsEntry("nbGroupes", 2).containsEntry("nbReponses", 2)
                    .containsEntry("nbParticipantsModifies", 1);
            assertThat(champs.toString()).doesNotContain("ldap", "Chloé");
        });
    }

    @Test
    void un_groupe_inconnu_n_ecrit_rien() {
        assertThatThrownBy(() -> corriger(SEANCE, LIBRE, ENSEIGNANT, new DecisionGroupe("ldap", Decision.REFUSEE),
                new DecisionGroupe("disparu", Decision.VALIDEE)))
                .isInstanceOf(GroupeInconnuException.class);
        assertThat(appels).doesNotContain("corrections", "reponses", "scores", "journal");
    }

    @Test
    void chaque_precondition_refusee_leve_son_exception_sans_ecriture() {
        assertThatThrownBy(() -> corriger(99L, LIBRE, ENSEIGNANT, new DecisionGroupe("ldap", Decision.VALIDEE)))
                .isInstanceOf(SeanceIntrouvableException.class);
        assertThatThrownBy(() -> corriger(SEANCE, LIBRE, 8L, new DecisionGroupe("ldap", Decision.VALIDEE)))
                .isInstanceOf(AccesSeanceRefuseException.class);
        assertThatThrownBy(() -> corriger(EN_COURS, LIBRE, ENSEIGNANT, new DecisionGroupe("ldap", Decision.VALIDEE)))
                .isInstanceOf(SeanceNonTermineeException.class);
        assertThatThrownBy(() -> corriger(SEANCE, 99L, ENSEIGNANT, new DecisionGroupe("ldap", Decision.VALIDEE)))
                .isInstanceOf(QuestionIntrouvableException.class);
        assertThatThrownBy(() -> corriger(SEANCE, QCM, ENSEIGNANT, new DecisionGroupe("ldap", Decision.VALIDEE)))
                .isInstanceOf(QuestionNonLibreException.class);
        assertThat(appels).doesNotContain("groupes", "corrections", "journal");
    }

    private final class Seances implements SeanceACorrigerRepository {
        @Override
        public Optional<SeanceACorriger> trouverPourCorrection(Long idSession) {
            appels.add("verrouSeance");
            return Optional.ofNullable(seances.get(idSession));
        }

        @Override
        public Optional<SeanceACorriger> trouverPourLecture(Long idSession) {
            appels.add("lectureSeance");
            return Optional.ofNullable(seances.get(idSession));
        }
    }

    private final class Questions implements QuestionACorrigerRepository {
        @Override
        public Optional<QuestionACorriger> trouver(Long idSession, Long idQuestion) {
            appels.add("question");
            return Optional.ofNullable(questions.get(idQuestion));
        }
    }

    private final class Reponses implements ReponseLibreRepository {
        @Override
        public List<GroupeReponses> trouverGroupes(Long idSession, Long idQuestion) {
            appels.add("groupes");
            return List.of(
                    new GroupeReponses("ldap", "LDAP", List.of(new ReponseACorriger(1L, 101L, "ldap", 0, 1000,
                            StatutCorrection.ACCEPTEE_PAR_MOTIF, null))),
                    new GroupeReponses("annuaire ldap", "Annuaire LDAP", List.of(new ReponseACorriger(2L, 102L,
                            "annuaire ldap", 12_000, 0, StatutCorrection.A_EXAMINER, null))));
        }

        @Override
        public void mettreAJour(List<ReponseACorriger> reponses) {
            appels.add("reponses");
            reponsesEcrites.addAll(reponses);
        }
    }

    private final class Corrections implements CorrectionRepository {
        @Override
        public List<Correction> enregistrer(List<Correction> corrections) {
            appels.add("corrections");
            List<Correction> avecId = new ArrayList<>();
            for (Correction c : corrections) {
                avecId.add(c.avecId(500L + avecId.size()));
            }
            correctionsEnregistrees.addAll(avecId);
            return avecId;
        }
    }

    private final class Scores implements ParticipantScoreRepository {
        @Override
        public List<ScoreModifie> recalculerScores(Long idSession) {
            appels.add("scores");
            return List.of(new ScoreModifie(102L, "Chloé", 0, 800));
        }
    }

    private final class Journal implements JournalEvenements {
        @Override
        public void evenement(String nom, Map<String, Object> champs) {
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            appels.add("journal");
            assertThat(nom).isEqualTo("reponses_libres_corrigees");
            actionsSensibles.add(champs);
        }
    }
}

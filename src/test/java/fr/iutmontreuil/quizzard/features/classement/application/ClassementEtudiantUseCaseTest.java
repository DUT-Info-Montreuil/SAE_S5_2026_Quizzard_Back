package fr.iutmontreuil.quizzard.features.classement.application;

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

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ParticipantConnecte;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.DiffuseurClassement;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipantSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneClassement;
import fr.iutmontreuil.quizzard.features.classement.domain.RangParticipant;
import fr.iutmontreuil.quizzard.features.classement.domain.ScoreAClasser;
import fr.iutmontreuil.quizzard.features.classement.domain.SeanceAClasser;
import fr.iutmontreuil.quizzard.features.classement.domain.SessionClasseeIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.JetonParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantInvalideException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC12 : reprise du rang par l'étudiant et publication du classement projeté, avec des ports simulés. */
class ClassementEtudiantUseCaseTest {

    private static final Long ID_SESSION = 7L;
    private static final String CODE = "CODE";
    private static final LocalDateTime ENTREE = LocalDateTime.of(2026, 12, 7, 10, 0);

    private final Participants participants = new Participants();
    private final Seances seances = new Seances();
    private final List<String> codesDiffuses = new ArrayList<>();
    private final List<ClassementProjete> diffuses = new ArrayList<>();
    private final Map<String, Map<String, Object>> journal = new HashMap<>();

    private final DiffuseurClassement diffuseur = (code, classement) -> {
        codesDiffuses.add(code);
        diffuses.add(classement);
    };

    private final JournalEvenements journalEvenements = new JournalEvenements() {
        @Override
        public void evenement(String nom, Map<String, Object> champs) {
            journal.put(nom, champs);
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
            journal.put(nom, champs);
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            journal.put(nom, champs);
        }
    };

    private final ConsulterMonRangUseCase consulterMonRang = new ConsulterMonRangUseCase(participants, seances);
    private final PublierClassementUseCase publier = new PublierClassementUseCase(participants, seances, diffuseur,
            journalEvenements, Clock.fixed(Instant.parse("2026-12-08T14:00:00Z"), ZoneOffset.UTC));

    private static ScoreAClasser score(long id, String pseudo, int total, int pointsDerniere) {
        return new ScoreAClasser(id, pseudo, total, 1000, ENTREE.plusSeconds(id), 0, 0, true, pointsDerniere, 0);
    }

    private void seanceAvecUneQuestionClose(EtatSession etat) {
        participants.etat = etat;
        seances.seance = new SeanceAClasser(ID_SESSION, 3L, "Quiz 1", 1, false, List.of(11L, 12L));
        seances.scores = List.of(score(1, "Alice", 200, 200), score(2, "Bob", 900, 900));
    }

    private void jeton(String jeton, long idParticipant, EtatSession etat) {
        participants.parEmpreinte.put(JetonParticipant.empreinte(jeton),
                new ParticipantConnecte(idParticipant, ID_SESSION, etat));
    }

    // --- Reprise du rang ---

    @Test
    void la_reprise_renvoie_la_ligne_du_seul_participant() {
        seanceAvecUneQuestionClose(EtatSession.EN_COURS);
        jeton("jeton-alice", 1, EtatSession.EN_COURS);

        RangParticipant rang = consulterMonRang.executer(CODE, "jeton-alice");

        assertThat(rang).isEqualTo(new RangParticipant(1, 2, 2, 0, 200, 200));
        assertThat(seances.questionsLues).as("dernière question close").containsExactly(11L);
    }

    @Test
    void un_code_inconnu_trop_long_ou_vide_donne_session_introuvable() {
        assertThatThrownBy(() -> consulterMonRang.executer("INCONNU", "jeton-alice"))
                .isInstanceOf(SessionClasseeIntrouvableException.class);
        assertThatThrownBy(() -> consulterMonRang.executer("INCONNU", null))
                .isInstanceOf(SessionClasseeIntrouvableException.class);
        assertThatThrownBy(() -> consulterMonRang.executer("x".repeat(33), "jeton-alice"))
                .isInstanceOf(SessionClasseeIntrouvableException.class);
        assertThatThrownBy(() -> consulterMonRang.executer(" ", "jeton-alice"))
                .isInstanceOf(SessionClasseeIntrouvableException.class);
    }

    @Test
    void un_jeton_absent_ou_inconnu_donne_jeton_invalide() {
        assertThatThrownBy(() -> consulterMonRang.executer(CODE, null))
                .isInstanceOf(ParticipantInvalideException.class);
        assertThatThrownBy(() -> consulterMonRang.executer(CODE, "jeton-inconnu"))
                .isInstanceOf(ParticipantInvalideException.class);
    }

    @Test
    void une_seance_close_donne_jeton_invalide() {
        seanceAvecUneQuestionClose(EtatSession.CLOTUREE);
        jeton("jeton-alice", 1, EtatSession.CLOTUREE);

        assertThatThrownBy(() -> consulterMonRang.executer(CODE, "jeton-alice"))
                .isInstanceOf(ParticipantInvalideException.class);
    }

    // --- Publication à la clôture ---

    @Test
    void la_cloture_diffuse_le_classement_projete_et_trace_sa_duree() {
        seanceAvecUneQuestionClose(EtatSession.EN_COURS);

        publier.executer(ID_SESSION, CODE);

        assertThat(codesDiffuses).containsExactly(CODE);
        assertThat(diffuses.getFirst().lignes()).extracting(LigneClassement::pseudonyme)
                .containsExactly("Bob", "Alice");
        assertThat(journal.get("classement_publie"))
                .containsEntry("idSession", ID_SESSION)
                .containsEntry("position", 1)
                .containsEntry("nbParticipants", 2)
                .containsEntry("dureeMs", 0L)
                .doesNotContainValue(CODE);
    }

    @Test
    void une_seance_close_ne_diffuse_rien() {
        seanceAvecUneQuestionClose(EtatSession.CLOTUREE);

        publier.executer(ID_SESSION, CODE);

        assertThat(diffuses).isEmpty();
        assertThat(journal.get("classement_non_publie")).containsEntry("raison", "seance_non_en_cours");
    }

    @Test
    void une_seance_sans_participant_ne_diffuse_rien() {
        seanceAvecUneQuestionClose(EtatSession.EN_COURS);
        seances.scores = List.of();

        publier.executer(ID_SESSION, CODE);

        assertThat(diffuses).isEmpty();
        assertThat(journal.get("classement_non_publie")).containsEntry("raison", "aucun_participant");
    }

    @Test
    void une_seance_inconnue_ne_diffuse_rien() {
        publier.executer(ID_SESSION, CODE);

        assertThat(diffuses).isEmpty();
        assertThat(journal.get("classement_non_publie")).containsEntry("raison", "seance_introuvable");
    }

    private static final class Participants implements ParticipantSeanceRepository {

        final Map<String, ParticipantConnecte> parEmpreinte = new HashMap<>();
        EtatSession etat;

        @Override
        public Optional<ParticipantConnecte> trouverParJeton(String codeAcces, String empreinteJeton) {
            return CODE.equals(codeAcces) ? Optional.ofNullable(parEmpreinte.get(empreinteJeton)) : Optional.empty();
        }

        @Override
        public boolean existeSeance(String codeAcces) {
            return CODE.equals(codeAcces);
        }

        @Override
        public Optional<EtatSession> etat(Long idSession) {
            return Optional.ofNullable(etat);
        }
    }

    private static final class Seances implements ClassementSeanceRepository {

        SeanceAClasser seance;
        List<ScoreAClasser> scores = List.of();
        final List<Long> questionsLues = new ArrayList<>();

        @Override
        public Optional<SeanceAClasser> trouver(Long idSession) {
            return Optional.ofNullable(seance);
        }

        @Override
        public List<ScoreAClasser> scores(Long idSession, Long idQuestionOuverte, Long idQuestionDerniereCloture) {
            if (idQuestionDerniereCloture != null) {
                questionsLues.add(idQuestionDerniereCloture);
            }
            return scores;
        }
    }
}

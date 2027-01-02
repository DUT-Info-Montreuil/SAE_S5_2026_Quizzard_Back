package fr.iutmontreuil.quizzard.features.resultat.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.resultat.application.port.ResultatRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.ExportCsv;
import fr.iutmontreuil.quizzard.features.resultat.domain.IdentiteEtudiant;
import fr.iutmontreuil.quizzard.features.resultat.domain.ParticipantSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.ReponseSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceConsultee;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceNonTermineeException;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceResumee;
import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC18 avec des doublures en mémoire : contrôles, ordre des appels et trace de l'export. */
class ExporterResultatsUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long SEANCE = 1L;
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 10, 6, 10, 15);

    private final List<String> appels = new ArrayList<>();
    private final Map<String, Map<String, Object>> actionsSensibles = new HashMap<>();

    private ExporterResultatsUseCase useCase(Long idProprietaire, EtatSession etat, JournalEvenements journal) {
        return new ExporterResultatsUseCase(new Resultats(idProprietaire, etat), () -> ENSEIGNANT, journal);
    }

    @Test
    void l_export_lit_la_seance_puis_ecrit_la_trace() {
        ExportCsv export = useCase(ENSEIGNANT, EtatSession.CLOTUREE, new Journal()).executer(SEANCE);

        assertThat(appels).containsExactly("seance", "questions", "participants", "reponses", "journal");
        assertThat(export.nomFichier()).isEqualTo("resultats-quiz-2026-10-06-provisoire.csv");
        assertThat(export.contenu()).endsWith("1;Roux;Camille;croux;oui;Capybara;300;300\r\n");
    }

    @Test
    void l_export_est_une_action_sensible_sans_identite_ni_pseudonyme_ni_nom_de_fichier() {
        useCase(ENSEIGNANT, EtatSession.CLOTUREE, new Journal()).executer(SEANCE);

        assertThat(actionsSensibles).containsOnly(Map.entry("resultats_exportes", Map.of("cible", SEANCE,
                "estNote", true, "nbQuestions", 1, "nbParticipants", 1, "nbReponsesAExaminer", 1)));
    }

    @Test
    void une_seance_refusee_n_est_ni_lue_ni_journalisee() {
        assertThatThrownBy(() -> useCase(ENSEIGNANT, EtatSession.CLOTUREE, new Journal()).executer(99L))
                .isInstanceOf(SeanceIntrouvableException.class);
        // Propriétaire contrôlé avant l'état : la séance en cours d'un autre est refusée en 403.
        assertThatThrownBy(() -> useCase(8L, EtatSession.EN_COURS, new Journal()).executer(SEANCE))
                .isInstanceOf(AccesSeanceRefuseException.class);
        assertThatThrownBy(() -> useCase(ENSEIGNANT, EtatSession.EN_COURS, new Journal()).executer(SEANCE))
                .isInstanceOf(SeanceNonTermineeException.class)
                .hasMessage("Cette séance n'est pas encore terminée.");
        assertThat(appels).containsOnly("seance");
        assertThat(actionsSensibles).isEmpty();
    }

    @Test
    void un_export_qui_ne_peut_pas_etre_journalise_echoue() {
        JournalEvenements enPanne = new Journal() {
            @Override
            public void actionSensible(String nom, Map<String, Object> champs) {
                throw new IllegalStateException("panne simulée");
            }
        };

        assertThatThrownBy(() -> useCase(ENSEIGNANT, EtatSession.CLOTUREE, enPanne).executer(SEANCE))
                .isInstanceOf(IllegalStateException.class);
    }

    private class Journal implements JournalEvenements {

        @Override
        public void evenement(String nom, Map<String, Object> champs) {
            throw new AssertionError("Un export est une action sensible");
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
            throw new AssertionError("Aucune règle refusée à tracer");
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            appels.add("journal");
            actionsSensibles.put(nom, champs);
        }
    }

    private class Resultats implements ResultatRepository {

        private final SeanceConsultee seance;

        Resultats(Long idProprietaire, EtatSession etat) {
            this.seance = new SeanceConsultee(SEANCE, idProprietaire, "Quiz", DATE, true, etat);
        }

        @Override
        public Optional<SeanceConsultee> trouverSeance(Long idSession) {
            appels.add("seance");
            return SEANCE.equals(idSession) ? Optional.of(seance) : Optional.empty();
        }

        @Override
        public List<QuestionSeance> listerQuestions(Long idSession) {
            appels.add("questions");
            return List.of(new QuestionSeance(10L, 1, "?", TypeQuestion.REPONSE_LIBRE, List.of(), 0));
        }

        @Override
        public List<ParticipantSeance> listerParticipants(Long idSession) {
            appels.add("participants");
            return List.of(new ParticipantSeance(100L, "Capybara", new IdentiteEtudiant("Camille", "Roux", "croux"),
                    true, 300, DATE));
        }

        @Override
        public List<ReponseSeance> listerReponses(Long idSession) {
            appels.add("reponses");
            return List.of(new ReponseSeance(100L, 10L, 300, 1000, StatutCorrection.A_EXAMINER, Set.of(), 0));
        }

        @Override
        public boolean coursAppartient(Long idCours, Long idEnseignant) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<SeanceResumee> seancesCloturees(Long idCours) {
            throw new UnsupportedOperationException();
        }
    }
}

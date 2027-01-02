package fr.iutmontreuil.quizzard.features.resultat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionSeance.PropositionSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatQuestion.Repartition;
import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/** Calcul des résultats d'une séance (UC17), sans base, et contrôle de la séance consultée. */
class ResultatSessionTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 10, 6, 10, 0);
    private static final SeanceConsultee NOTEE = seance(true, EtatSession.CLOTUREE);

    private static SeanceConsultee seance(boolean estNote, EtatSession etat) {
        return new SeanceConsultee(1L, 10L, "Quiz", T0.plusMinutes(15), estNote, etat);
    }

    private static final QuestionSeance QCM = new QuestionSeance(100L, 1, "Port HTTP ?", TypeQuestion.QCM,
            List.of(new PropositionSeance(1L, "80"), new PropositionSeance(2L, "21")), 0);

    private static ParticipantSeance participant(long id, int score, int secondesApresT0) {
        return new ParticipantSeance(id, "P" + id, new IdentiteEtudiant("Prénom", "Nom" + id, null), true, score,
                T0.plusSeconds(secondesApresT0));
    }

    private static ReponseSeance qcm(long idParticipant, int points, long tempsMs, Long... cochees) {
        return new ReponseSeance(idParticipant, 100L, points, tempsMs, StatutCorrection.SANS_OBJET, Set.of(cochees), 0);
    }

    @Test
    void le_taux_de_reussite_compte_les_absents_pour_zero_et_le_temps_moyen_ne_compte_que_les_reponses() {
        ResultatSession r = ResultatSession.calculer(NOTEE, List.of(QCM),
                List.of(participant(1, 1000, 0), participant(2, 0, 1), participant(3, 0, 2), participant(4, 0, 3)),
                List.of(qcm(1, 1000, 2000, 1L), qcm(2, 0, 5000, 2L)));

        ResultatQuestion q = r.questions().getFirst();
        assertThat(q.tauxReussite()).isEqualTo(0.25);
        assertThat(q.tempsMoyenMs()).isEqualTo(3500);
        assertThat(q.repartition()).containsExactly(new Repartition("A", "80", 1), new Repartition("B", "21", 1));
        assertThat(r.synthese()).isEqualTo(new ResultatSession.Synthese(0.25, 250L, 3500L));
    }

    @Test
    void les_ex_aequo_partagent_le_rang_le_rang_suivant_est_saute_et_ils_s_affichent_dans_l_ordre_alphabetique() {
        ResultatSession r = ResultatSession.calculer(NOTEE, List.of(QCM),
                List.of(participant(1, 500, 0), participant(2, 500, 1), participant(3, 500, 2),
                        participant(4, 900, 3), participant(5, 100, 4)),
                List.of(qcm(1, 500, 3000), qcm(2, 500, 1000), qcm(3, 500, 3000), qcm(4, 900, 9000),
                        qcm(5, 100, 500)));

        // P1, P2 et P3 à égalité : même rang, affichés par pseudonyme ; le temps (P2 le plus rapide) ne compte pas.
        // P5 vient après trois ex aequo de rang 2 : il est 5e (1, 2, 2, 2, 5).
        assertThat(r.participants()).extracting(ResultatParticipant::idParticipant)
                .containsExactly(4L, 1L, 2L, 3L, 5L);
        assertThat(r.participants()).extracting(ResultatParticipant::rang).containsExactly(1, 2, 2, 2, 5);
    }

    @Test
    void sans_reponse_les_points_d_une_question_valent_zero() {
        ResultatSession r = ResultatSession.calculer(NOTEE, List.of(QCM), List.of(participant(1, 0, 0)), List.of());

        assertThat(r.participants().getFirst().points())
                .containsExactly(new ResultatParticipant.PointsQuestion(100L, 0));
        assertThat(r.questions().getFirst().tempsMoyenMs()).isNull();
        assertThat(r.synthese().tempsMoyenMs()).isNull();
    }

    @Test
    void sans_participant_les_valeurs_sans_objet_sont_nulles() {
        ResultatSession r = ResultatSession.calculer(NOTEE, List.of(QCM), List.of(), List.of());

        assertThat(r.questions().getFirst().tauxReussite()).isNull();
        assertThat(r.synthese()).isEqualTo(new ResultatSession.Synthese(null, null, null));
    }

    @Test
    void la_repartition_d_une_reponse_libre_et_de_points_a_relier_suit_leurs_categories() {
        QuestionSeance libre = new QuestionSeance(200L, 1, "?", TypeQuestion.REPONSE_LIBRE, List.of(), 0);
        QuestionSeance relier = new QuestionSeance(300L, 2, "?", TypeQuestion.POINTS_A_RELIER, List.of(), 3);
        List<ReponseSeance> reponses = List.of(
                new ReponseSeance(1L, 200L, 1000, 0, StatutCorrection.ACCEPTEE_PAR_MOTIF, Set.of(), 0),
                new ReponseSeance(2L, 200L, 800, 0, StatutCorrection.VALIDEE, Set.of(), 0),
                new ReponseSeance(3L, 200L, 0, 0, StatutCorrection.A_EXAMINER, Set.of(), 0),
                new ReponseSeance(4L, 200L, 0, 0, StatutCorrection.REFUSEE, Set.of(), 0),
                new ReponseSeance(1L, 300L, 1000, 0, StatutCorrection.SANS_OBJET, Set.of(), 3),
                new ReponseSeance(2L, 300L, 300, 0, StatutCorrection.SANS_OBJET, Set.of(), 1),
                new ReponseSeance(3L, 300L, 0, 0, StatutCorrection.SANS_OBJET, Set.of(), 0));

        ResultatSession r = ResultatSession.calculer(NOTEE, List.of(libre, relier),
                List.of(participant(1, 0, 0), participant(2, 0, 1), participant(3, 0, 2), participant(4, 0, 3)),
                reponses);

        assertThat(r.questions().get(0).repartition()).extracting(Repartition::cle, Repartition::nombre)
                .containsExactly(tuple("ACCEPTEES", 2), tuple("A_EXAMINER", 1), tuple("REFUSEES", 1));
        assertThat(r.questions().get(1).repartition()).extracting(Repartition::cle, Repartition::nombre)
                .containsExactly(tuple("TOUTES", 1), tuple("PARTIEL", 1), tuple("AUCUNE", 1));
        assertThat(r.nbReponsesAExaminer()).isEqualTo(1);
    }

    @Test
    void l_identite_n_est_gardee_que_pour_un_quiz_note() {
        List<ParticipantSeance> participants = List.of(participant(1, 0, 0));

        assertThat(ResultatSession.calculer(NOTEE, List.of(QCM), participants, List.of())
                .participants().getFirst().identite().libelle()).isEqualTo("Prénom Nom1");
        assertThat(ResultatSession.calculer(seance(false, EtatSession.CLOTUREE), List.of(QCM), participants,
                List.of()).participants().getFirst().identite()).isNull();
    }

    @Test
    void une_reponse_hors_de_la_seance_est_une_erreur_de_programmation() {
        assertThatThrownBy(() -> ResultatSession.calculer(NOTEE, List.of(QCM), List.of(participant(1, 0, 0)),
                List.of(qcm(99, 0, 0)))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void la_seance_d_un_autre_enseignant_est_refusee_avant_de_regarder_son_etat() {
        assertThatThrownBy(() -> seance(true, EtatSession.EN_COURS).verifierConsultable(11L))
                .isInstanceOf(AccesSeanceRefuseException.class);
        assertThatThrownBy(() -> seance(true, EtatSession.EN_COURS).verifierConsultable(10L))
                .isInstanceOf(SeanceNonTermineeException.class)
                .hasMessage("Cette séance n'est pas encore terminée.");
        NOTEE.verifierConsultable(10L);
    }
}

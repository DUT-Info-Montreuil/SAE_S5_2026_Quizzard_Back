package fr.iutmontreuil.quizzard.features.seance.application;

import static fr.iutmontreuil.quizzard.features.seance.application.Doublures.CODE;
import static fr.iutmontreuil.quizzard.features.seance.application.Doublures.ID_PARTICIPANT;
import static fr.iutmontreuil.quizzard.features.seance.application.Doublures.ID_QUESTION;
import static fr.iutmontreuil.quizzard.features.seance.application.Doublures.ID_SESSION;
import static fr.iutmontreuil.quizzard.features.seance.application.Doublures.JETON;
import static fr.iutmontreuil.quizzard.features.seance.application.Doublures.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.application.dto.EtatSeanceEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion.Dimensions;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionPourEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionPourEtudiant.Choix;
import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.Paire;
import fr.iutmontreuil.quizzard.features.seance.domain.Participant;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantInvalideException;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionPointsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.ScoreParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/** État de la séance vu par l'étudiant : question ouverte sans réponses attendues, déjà répondu, score. */
class LireEtatSeanceUseCaseTest {

    private final Doublures.Sessions sessions = new Doublures.Sessions();
    private final Doublures.Participants participants = new Doublures.Participants();
    private final Doublures.Questions questions = new Doublures.Questions();
    private final Doublures.Reponses reponses = new Doublures.Reponses();
    private final DoublesLancement.Suivi suivi = new DoublesLancement.Suivi();
    private final DoublesLancement.Images images = new DoublesLancement.Images();
    private LireEtatSeanceUseCase useCase;

    /** Score d'un participant ; {@code pointsQuestion} : ce que la question courante lui a rapporté. */
    private static ScoreParticipant score(Long idParticipant, int scoreTotal, int pointsQuestion) {
        return new ScoreParticipant(idParticipant, "P" + idParticipant, scoreTotal, 10_000,
                MAINTENANT.minusMinutes(idParticipant),
                pointsQuestion > 0, pointsQuestion, pointsQuestion > 0 ? 2_000 : 0);
    }

    @BeforeEach
    void preparer() {
        sessions.parCode.put(CODE, Doublures.seanceEnCours());
        participants.ajouter(JETON, new Participant(ID_PARTICIPANT, ID_SESSION, 1250));
        questions.parId.put(ID_QUESTION, Doublures.qcm());
        IdentificationParticipant identification = new IdentificationParticipant(sessions, participants);
        suivi.scores = List.of(score(ID_PARTICIPANT, 1250, 0));
        useCase = new LireEtatSeanceUseCase(identification, questions, reponses, suivi, images,
                DoublesLancement.GRAINES);
    }

    @Test
    void les_dimensions_des_images_de_la_question_et_des_propositions_sont_renvoyees() {
        images.parQuestion.put(ID_QUESTION, new ImagesQuestion(new Dimensions(1200, 800),
                Map.of(42L, new Dimensions(600, 400)), Map.of(), Map.of()));

        QuestionPourEtudiant question = useCase.executer(CODE, JETON).question();

        assertThat(question.image()).isEqualTo(new Dimensions(1200, 800));
        assertThat(question.propositions()).containsExactly(new Choix(41L, "LDAP"),
                new Choix(42L, "SMTP", new Dimensions(600, 400)));
    }

    @Test
    void les_dimensions_des_images_des_elements_a_relier_sont_renvoyees_de_leur_cote() {
        questions.parId.put(ID_QUESTION, new QuestionPointsARelier(ID_QUESTION, "Relie", 20,
                new Bareme(1000, true, true), List.of(new Paire(61L, "", "France"), new Paire(62L, "Rome", ""))));
        images.parQuestion.put(ID_QUESTION, new ImagesQuestion(null, Map.of(),
                Map.of(61L, new Dimensions(300, 200)), Map.of(62L, new Dimensions(400, 300))));

        QuestionPourEtudiant question = useCase.executer(CODE, JETON).question();
        ElementsARelier elements = ElementsARelier.melanger(List.of(61L, 62L), DoublesLancement.GRAINE);

        assertThat(question.elementsGauche()).containsExactlyInAnyOrder(
                new Choix(elements.idGauche(61L), "", new Dimensions(300, 200)), new Choix(elements.idGauche(62L), "Rome"));
        assertThat(question.elementsDroite()).containsExactlyInAnyOrder(new Choix(elements.idDroite(61L), "France"),
                new Choix(elements.idDroite(62L), "", new Dimensions(400, 300)));
    }

    @Test
    void la_question_ouverte_est_renvoyee_sans_les_reponses_attendues() {
        EtatSeanceEtudiant etat = useCase.executer(CODE, JETON);

        QuestionPourEtudiant question = etat.question();
        assertThat(question.idQuestion()).isEqualTo(ID_QUESTION);
        assertThat(question.type()).isEqualTo(TypeQuestion.QCM);
        assertThat(question.position()).isEqualTo(1);
        assertThat(question.echeance()).isEqualTo(MAINTENANT.plusSeconds(15));
        assertThat(question.propositions()).containsExactly(new Choix(41L, "LDAP"), new Choix(42L, "SMTP"));
        assertThat(question.choixMultiple()).isFalse();
        assertThat(etat.dejaRepondu()).isFalse();
        assertThat(etat.scoreTotal()).isEqualTo(1250);
    }

    @Test
    void sans_question_ouverte_la_question_est_nulle() {
        sessions.parCode.put(CODE, new SessionQuiz(ID_SESSION, CODE, EtatSession.PREPAREE, false, 0, null, null, false));
        EtatSeanceEtudiant etat = useCase.executer(CODE, JETON);
        assertThat(etat.question()).isNull();
        assertThat(etat.dejaRepondu()).isFalse();
    }

    @Test
    void les_colonnes_a_relier_sont_melangees_de_la_meme_facon_a_chaque_lecture() {
        questions.parId.put(ID_QUESTION, new QuestionPointsARelier(ID_QUESTION, "Relie", 20,
                new Bareme(1000, true, true), List.of(new Paire(61L, "80", "HTTP"), new Paire(62L, "53", "DNS"),
                new Paire(63L, "25", "SMTP"), new Paire(64L, "22", "SSH"))));

        QuestionPourEtudiant premiere = useCase.executer(CODE, JETON).question();
        QuestionPourEtudiant seconde = useCase.executer(CODE, JETON).question();

        assertThat(premiere.elementsGauche()).extracting(Choix::libelle)
                .containsExactlyInAnyOrder("80", "53", "25", "22");
        assertThat(premiere.elementsDroite()).extracting(Choix::libelle)
                .containsExactlyInAnyOrder("HTTP", "DNS", "SMTP", "SSH");
        assertThat(seconde).isEqualTo(premiere);
        assertThat(premiere.propositions()).isEmpty();
        // Les éléments ne portent plus l'identifiant de leur paire : 1 à 4 dans l'ordre d'affichage de chaque colonne.
        assertThat(premiere.elementsGauche()).extracting(Choix::id).containsExactly(1L, 2L, 3L, 4L);
        assertThat(premiere.elementsDroite()).extracting(Choix::id).containsExactly(1L, 2L, 3L, 4L);
    }

    @Test
    void pendant_une_question_ouverte_ses_points_ne_comptent_pas_encore() {
        // QUIZZARD-84 : l'étudiant a gagné 800 points sur la question ouverte, qui le feraient passer devant.
        sessions.parCode.put(CODE, new SessionQuiz(ID_SESSION, CODE, EtatSession.EN_COURS, false, 2, ID_QUESTION,
                MAINTENANT.plusSeconds(15), false));
        suivi.scores = List.of(score(ID_PARTICIPANT, 2050, 800), score(20L, 1500, 0));

        EtatSeanceEtudiant etat = useCase.executer(CODE, JETON);

        assertThat(etat.scoreTotal()).isEqualTo(1250);
        assertThat(etat.rang()).isEqualTo(2);
        assertThat(etat.nombreParticipants()).isEqualTo(2);
    }

    @Test
    void entre_deux_questions_le_score_et_le_rang_comptent_la_question_close() {
        sessions.parCode.put(CODE, new SessionQuiz(ID_SESSION, CODE, EtatSession.EN_COURS, false, 2, ID_QUESTION,
                null, false));
        suivi.scores = List.of(score(ID_PARTICIPANT, 2050, 800), score(20L, 1500, 0));

        EtatSeanceEtudiant etat = useCase.executer(CODE, JETON);

        assertThat(etat.question()).isNull();
        assertThat(etat.scoreTotal()).isEqualTo(2050);
        assertThat(etat.rang()).isEqualTo(1);
    }

    @Test
    void avant_la_premiere_cloture_il_n_y_a_pas_de_rang() {
        suivi.scores = List.of(score(ID_PARTICIPANT, 800, 800), score(20L, 0, 0));

        EtatSeanceEtudiant etat = useCase.executer(CODE, JETON);

        assertThat(etat.scoreTotal()).isZero();
        assertThat(etat.rang()).isNull();
        assertThat(etat.nombreParticipants()).isEqualTo(2);
    }

    @Test
    void un_jeton_inconnu_est_refuse() {
        assertThatThrownBy(() -> useCase.executer(CODE, "inconnu")).isInstanceOf(ParticipantInvalideException.class);
    }
}

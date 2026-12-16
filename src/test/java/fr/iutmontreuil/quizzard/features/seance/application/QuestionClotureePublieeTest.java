package fr.iutmontreuil.quizzard.features.seance.application;

import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.ID_ENSEIGNANT;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.ID_QUIZ;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.qcm;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.quiz;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.relier;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.application.dto.LancerQuizDto;
import fr.iutmontreuil.quizzard.shared.application.evenement.QuestionCloturee;

/**
 * Point d'accroche de l'UC12 « Consulter le classement » dans l'UC7 : chaque clôture de question publie
 * {@link QuestionCloturee}, que la feature {@code classement} écoute pour diffuser le classement projeté.
 */
class QuestionClotureePublieeTest {

    private final DoublesLancement doubles = new DoublesLancement();

    private Long lancerEtDemarrer() {
        doubles.quizzes.ajouter(quiz(qcm(1, 3), relier(2, 5)));
        Long id = doubles.lancer().executer(new LancerQuizDto(ID_QUIZ, ID_ENSEIGNANT, false)).seance().idSession();
        doubles.demarrer().executer(id, ID_ENSEIGNANT);
        return id;
    }

    private String codeAcces(Long idSession) {
        return doubles.seances.parId.get(idSession).codeAcces();
    }

    @Test
    void ouvrir_une_question_ne_publie_rien() {
        lancerEtDemarrer();

        assertThat(doubles.evenements).isEmpty();
    }

    @Test
    void clore_une_question_publie_question_cloturee_avec_sa_position() {
        Long id = lancerEtDemarrer();

        doubles.clore().executer(id, ID_ENSEIGNANT);

        assertThat(doubles.evenements).containsExactly(new QuestionCloturee(id, codeAcces(id), 1L, 1));
    }

    @Test
    void la_cloture_a_l_echeance_publie_aussi_question_cloturee() {
        Long id = lancerEtDemarrer();
        doubles.horloge.avancer(Duration.ofSeconds(20));

        doubles.clore().executerAEcheance(id, 1);

        assertThat(doubles.evenements).containsExactly(new QuestionCloturee(id, codeAcces(id), 1L, 1));
    }

    @Test
    void le_code_d_acces_n_apparait_pas_dans_le_texte_de_l_evenement() {
        QuestionCloturee evenement = new QuestionCloturee(7L, "code-secret", 12L, 3);

        assertThat(evenement.toString()).doesNotContain("code-secret").contains("idSession=7", "position=3");
    }
}

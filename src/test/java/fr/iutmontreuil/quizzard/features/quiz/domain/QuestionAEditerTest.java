package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuLibre;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuQcm;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;

/** Question vue par l'UC4 : séance en cours, image, points partiels, idempotence et copie d'une question jouée. */
class QuestionAEditerTest {

    private static final ContenuQcm QCM = new ContenuQcm("Q", List.of(new PropositionSaisie("A", true),
            new PropositionSaisie("B", false)));
    private static final ContenuLibre LIBRE = new ContenuLibre("Q", List.of(new MotifSaisi("a", ModeMotif.SIMPLE)));

    private static Image image(Long idImage, Long idQuestion) {
        return new Image(idImage, 7L, idQuestion, "i.png", "images/i.png", "image/png", 10, 4, 3, "e".repeat(64),
                LocalDateTime.of(2026, 12, 4, 10, 0));
    }

    private static QuestionAEditer question(boolean enSeance, boolean verrouillee, boolean pointsPartiels) {
        return new QuestionAEditer(1L, 10L, enSeance, verrouillee, QCM, 50L, pointsPartiels);
    }

    @Test
    void une_seance_en_cours_refuse_la_modification() {
        assertThatThrownBy(() -> question(true, false, false).verifierModifiable())
                .isInstanceOf(QuizEnSeanceException.class);
        question(false, true, false).verifierModifiable();
    }

    @Test
    void passer_en_reponse_libre_remet_les_points_partiels_a_faux() {
        QuestionAEditer question = question(false, false, true);

        assertThat(question.definirContenu(LIBRE, null)).isTrue();
        assertThat(question.pointsPartiels()).isFalse();
        assertThat(question.contenu()).isEqualTo(LIBRE);
        assertThat(question.idImage()).isNull();
        assertThat(question(false, false, true).definirContenu(QCM, null)).isFalse();
    }

    @Test
    void une_image_d_une_autre_question_est_refusee() {
        QuestionAEditer question = question(false, false, false);

        assertThatThrownBy(() -> question.definirContenu(QCM, image(60L, 2L)))
                .isInstanceOf(ImageDejaRattacheeException.class);
        question.definirContenu(QCM, image(50L, 1L));
        question.definirContenu(QCM, image(61L, null));
        assertThat(question.idImage()).isEqualTo(61L);
    }

    @Test
    void le_meme_contenu_et_la_meme_image_ne_changent_rien() {
        QuestionAEditer question = question(false, false, false);

        assertThat(question.aDeja(QCM, 50L)).isTrue();
        assertThat(question.aDeja(QCM, null)).isFalse();
        assertThat(question.aDeja(LIBRE, 50L)).isFalse();
    }

    @Test
    void la_copie_d_une_question_verrouillee_n_est_pas_verrouillee() {
        QuestionAEditer copie = question(false, true, true).dupliquer();

        assertThat(copie.idQuestion()).isNull();
        assertThat(copie.estVerrouillee()).isFalse();
        assertThat(copie.idQuiz()).isEqualTo(10L);
        assertThat(copie.contenu()).isEqualTo(QCM);
        assertThat(copie.idImage()).isEqualTo(50L);
        assertThat(copie.pointsPartiels()).isTrue();
    }

    @Test
    void une_image_vide_ou_de_plus_de_2_mo_est_refusee() {
        assertThatThrownBy(() -> Image.controler(0)).isInstanceOf(ImageIllisibleException.class);
        assertThatThrownBy(() -> Image.controler(Image.TAILLE_MAX_OCTETS + 1))
                .isInstanceOf(ImageTropVolumineuseException.class);
        Image.controler(Image.TAILLE_MAX_OCTETS);
    }
}

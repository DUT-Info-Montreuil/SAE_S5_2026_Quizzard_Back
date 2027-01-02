package fr.iutmontreuil.quizzard.features.seance.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.cours.application.port.LectureFichiersCours;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageAServirEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.QuestionRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.SessionQuizRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.ImageQuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;

class ServirImageQuestionUseCaseTest {

    private static final String CODE = "ABC123";
    private static final Long OUVERTE = 7L;
    private static final Path FICHIER = Path.of("images", "schema.png");

    private final SessionQuizRepository sessions = mock(SessionQuizRepository.class);
    private final ImagesDeQuestion images = mock(ImagesDeQuestion.class);
    private final LectureFichiersCours fichiers = mock(LectureFichiersCours.class);
    private final QuestionRepository questions = mock(QuestionRepository.class);
    private final ServirImageQuestionUseCase cas = new ServirImageQuestionUseCase(sessions, questions, images,
            DoublesLancement.GRAINES, fichiers);

    private void seance(EtatSession etat, Long idQuestionOuverte) {
        when(sessions.trouverParCodeAcces(CODE)).thenReturn(Optional.of(new SessionQuiz(1L, CODE, etat, false, 1,
                idQuestionOuverte, LocalDateTime.of(2026, 12, 1, 10, 0), false)));
    }

    private void imageEnregistree() {
        when(images.trouver(OUVERTE)).thenReturn(Optional.of(new ImageDeQuestion(4, 3, "images/schema.png",
                "image/png")));
        when(fichiers.fichierLisible("images/schema.png")).thenReturn(Optional.of(FICHIER));
    }

    @Test
    void l_image_de_la_question_ouverte_est_servie() {
        seance(EtatSession.EN_COURS, OUVERTE);
        imageEnregistree();

        ImageAServirEtudiant image = cas.executer(CODE, OUVERTE);

        assertThat(image.fichier()).isEqualTo(FICHIER);
        assertThat(image.typeMime()).isEqualTo("image/png");
    }

    @Test
    void l_image_d_une_autre_question_n_est_pas_servie() {
        seance(EtatSession.EN_COURS, OUVERTE);
        imageEnregistree();

        assertThatThrownBy(() -> cas.executer(CODE, 8L)).isInstanceOf(ImageQuestionIntrouvableException.class);
    }

    @Test
    void rien_n_est_servi_avant_le_debut_ni_apres_la_fin_de_la_seance() {
        imageEnregistree();
        for (EtatSession etat : EtatSession.values()) {
            if (etat == EtatSession.EN_COURS) {
                continue;
            }
            seance(etat, OUVERTE);
            assertThatThrownBy(() -> cas.executer(CODE, OUVERTE))
                    .isInstanceOf(ImageQuestionIntrouvableException.class);
        }
    }

    @Test
    void une_question_sans_image_ou_dont_le_fichier_a_disparu_donne_introuvable() {
        seance(EtatSession.EN_COURS, OUVERTE);
        when(images.trouver(OUVERTE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cas.executer(CODE, OUVERTE)).isInstanceOf(ImageQuestionIntrouvableException.class);

        when(images.trouver(OUVERTE)).thenReturn(Optional.of(new ImageDeQuestion(4, 3, "images/schema.png",
                "image/png")));
        when(fichiers.fichierLisible("images/schema.png")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cas.executer(CODE, OUVERTE)).isInstanceOf(ImageQuestionIntrouvableException.class);
    }

    @Test
    void l_image_d_une_proposition_est_servie_pour_la_question_ouverte_seulement() {
        seance(EtatSession.EN_COURS, OUVERTE);
        when(images.trouverPourProposition(OUVERTE, 41L)).thenReturn(Optional.of(new ImageDeQuestion(4, 3,
                "images/schema.png", "image/png")));
        when(fichiers.fichierLisible("images/schema.png")).thenReturn(Optional.of(FICHIER));

        assertThat(cas.executer(CODE, OUVERTE, 41L).fichier()).isEqualTo(FICHIER);
        // Proposition d'une autre question, sans image ou fichier disparu : même refus.
        assertThatThrownBy(() -> cas.executer(CODE, OUVERTE, 42L))
                .isInstanceOf(ImageQuestionIntrouvableException.class);
        assertThatThrownBy(() -> cas.executer(CODE, 8L, 41L)).isInstanceOf(ImageQuestionIntrouvableException.class);
        seance(EtatSession.CLOTUREE, OUVERTE);
        assertThatThrownBy(() -> cas.executer(CODE, OUVERTE, 41L))
                .isInstanceOf(ImageQuestionIntrouvableException.class);
    }

    @Test
    void un_code_d_acces_inconnu_donne_seance_introuvable() {
        when(sessions.trouverParCodeAcces("INCONNU")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cas.executer("INCONNU", OUVERTE)).isInstanceOf(SessionIntrouvableException.class);
    }
}

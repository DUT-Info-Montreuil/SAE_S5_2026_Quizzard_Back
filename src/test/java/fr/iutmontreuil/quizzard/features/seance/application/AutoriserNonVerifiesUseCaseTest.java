package fr.iutmontreuil.quizzard.features.seance.application;

import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.ID_ENSEIGNANT;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.ID_QUIZ;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.qcm;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.quizNote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.application.dto.LancerQuizDto;
import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;

/** UC15, côté enseignant : autoriser les entrées non vérifiées pendant la séance. */
class AutoriserNonVerifiesUseCaseTest {

    private final DoublesLancement doubles = new DoublesLancement();
    private Long idSession;

    @BeforeEach
    void lancer() {
        doubles.quizzes.ajouter(quizNote(qcm(1, 3)));
        idSession = doubles.lancer().executer(new LancerQuizDto(ID_QUIZ, ID_ENSEIGNANT, false)).seance().idSession();
        doubles.journal.lignes.clear();
    }

    @Test
    void l_enseignant_autorise_puis_retire_et_chaque_changement_est_journalise() {
        assertThat(executer(true)).isTrue();
        assertThat(executer(false)).isFalse();

        assertThat(doubles.journal.lignes).extracting(ligne -> ligne.nom() + ligne.champs().get("autorise"))
                .containsExactly("mode_non_verifie_modifietrue", "mode_non_verifie_modifiefalse");
    }

    @Test
    void renvoyer_la_meme_valeur_ne_change_rien_et_n_est_pas_journalise() {
        assertThat(executer(false)).isFalse();

        assertThat(doubles.journal.lignes).isEmpty();
    }

    @Test
    void seul_le_proprietaire_d_une_seance_existante_decide() {
        assertThatThrownBy(() -> doubles.autoriserNonVerifies().executer(idSession, 99L, true))
                .isInstanceOf(AccesSeanceRefuseException.class);
        assertThatThrownBy(() -> doubles.autoriserNonVerifies().executer(987L, ID_ENSEIGNANT, true))
                .isInstanceOf(SeanceIntrouvableException.class);
    }

    private boolean executer(boolean autorise) {
        return doubles.autoriserNonVerifies().executer(idSession, ID_ENSEIGNANT, autorise).seance()
                .identiteNonVerifieeAutorisee();
    }
}

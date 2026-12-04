package fr.iutmontreuil.quizzard.features.resultat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import fr.iutmontreuil.quizzard.features.seance.domain.Motif;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;

/** Règles de l'UC16 : décision par groupe, points avec le barème figé, contrôle avant modification, motif testé. */
class CorrectionQuestionTest {

    private static final Long SEANCE = 5L;
    private static final Long ENSEIGNANT = 7L;
    private static final LocalDateTime MAINTENANT = LocalDateTime.of(2026, 12, 3, 10, 0);

    /** 1 000 points avec décroissance, T = 30 s (exemple du dossier de conception). */
    private static final QuestionACorriger QUESTION = new QuestionACorriger(9L, TypeQuestion.REPONSE_LIBRE,
            "Quel protocole ?", new Bareme(1000, true, false), 30, List.of(new Motif("ldap", ModeMotif.SIMPLE)));

    /** Vérificateur de test : le motif accepte un texte qui le contient ; « ( » est invalide. */
    private static final VerificateurMotif CONTIENT = new VerificateurMotif() {
        @Override
        public boolean accepte(Motif motif, String texteNormalise) {
            return texteNormalise.contains(motif.motif());
        }

        @Override
        public boolean estValide(Motif motif) {
            return VerificateurMotif.super.estValide(motif) && !motif.motif().contains("(");
        }
    };

    private static ReponseACorriger reponse(long id, String texte, long tempsMs, int points, StatutCorrection statut) {
        return new ReponseACorriger(id, 100 + id, texte, tempsMs, points, statut, null);
    }

    private ReponseACorriger alice;
    private ReponseACorriger bob;
    private ReponseACorriger chloe;
    private ReponseACorriger david;

    private CorrectionQuestion correction() {
        alice = reponse(1, "ldap", 0, 1000, StatutCorrection.ACCEPTEE_PAR_MOTIF);
        bob = reponse(2, "ldap", 6000, 900, StatutCorrection.ACCEPTEE_PAR_MOTIF);
        chloe = reponse(3, "annuaire ldap", 12000, 0, StatutCorrection.A_EXAMINER);
        david = reponse(4, "smtp", 0, 0, StatutCorrection.A_EXAMINER);
        return new CorrectionQuestion(SEANCE, QUESTION, List.of(
                new GroupeReponses("ldap", "LDAP", List.of(alice, bob)),
                new GroupeReponses("annuaire ldap", "Annuaire LDAP", List.of(chloe)),
                new GroupeReponses("smtp", "SMTP", List.of(david))));
    }

    @Test
    void une_reponse_validee_recoit_les_points_d_une_reponse_juste_avec_son_temps_de_reponse() {
        CorrectionQuestion correction = correction();

        ResultatCorrection resultat = correction.appliquer(
                List.of(new DecisionGroupe("annuaire ldap", Decision.VALIDEE)), ENSEIGNANT, MAINTENANT);

        // 1 000 × (1 − 0,4 / 2) = 800 points, en 12 s sur 30 s.
        assertThat(chloe.pointsFinaux()).isEqualTo(800);
        assertThat(chloe.statut()).isEqualTo(StatutCorrection.VALIDEE);
        assertThat(resultat.reponsesModifiees()).containsExactly(chloe);
        assertThat(resultat.corrections()).singleElement().satisfies(c -> {
            assertThat(c.idSession()).isEqualTo(SEANCE);
            assertThat(c.idQuestion()).isEqualTo(9L);
            assertThat(c.texteNormalise()).isEqualTo("annuaire ldap");
            assertThat(c.decision()).isEqualTo(Decision.VALIDEE);
            assertThat(c.dateDecision()).isEqualTo(MAINTENANT);
            assertThat(c.idEnseignant()).isEqualTo(ENSEIGNANT);
        });
        assertThat(resultat.resteAExaminer()).isEqualTo(1);
    }

    @Test
    void un_groupe_refuse_passe_a_zero_point_meme_accepte_par_un_motif() {
        CorrectionQuestion correction = correction();

        ResultatCorrection resultat = correction.appliquer(List.of(new DecisionGroupe("ldap", Decision.REFUSEE)),
                ENSEIGNANT, MAINTENANT);

        assertThat(resultat.reponsesModifiees()).containsExactly(alice, bob);
        assertThat(alice.pointsFinaux()).isZero();
        assertThat(bob.pointsFinaux()).isZero();
        assertThat(bob.statut()).isEqualTo(StatutCorrection.REFUSEE);
        assertThat(resultat.resteAExaminer()).isEqualTo(2);
    }

    @Test
    void valider_une_reponse_deja_acceptee_par_motif_change_son_statut_sans_changer_ses_points() {
        CorrectionQuestion correction = correction();

        ResultatCorrection resultat = correction.appliquer(List.of(new DecisionGroupe("ldap", Decision.VALIDEE)),
                ENSEIGNANT, MAINTENANT);

        assertThat(resultat.reponsesModifiees()).containsExactly(alice, bob);
        assertThat(alice.pointsFinaux()).isEqualTo(1000);
        assertThat(bob.pointsFinaux()).isEqualTo(900);
        assertThat(bob.statut()).isEqualTo(StatutCorrection.VALIDEE);
    }

    @Test
    void reprendre_la_meme_decision_ne_modifie_aucune_reponse_mais_redonne_la_correction() {
        CorrectionQuestion correction = correction();
        correction.appliquer(List.of(new DecisionGroupe("smtp", Decision.REFUSEE)), ENSEIGNANT, MAINTENANT);

        ResultatCorrection seconde = correction.appliquer(List.of(new DecisionGroupe("smtp", Decision.REFUSEE)),
                ENSEIGNANT, MAINTENANT.plusMinutes(1));

        assertThat(seconde.reponsesModifiees()).isEmpty();
        assertThat(seconde.corrections()).hasSize(1);
    }

    @Test
    void une_decision_sur_un_groupe_inconnu_est_refusee_avant_toute_modification() {
        CorrectionQuestion correction = correction();

        assertThatThrownBy(() -> correction.appliquer(List.of(new DecisionGroupe("ldap", Decision.REFUSEE),
                new DecisionGroupe("inconnu", Decision.VALIDEE)), ENSEIGNANT, MAINTENANT))
                .isInstanceOf(GroupeInconnuException.class)
                .hasMessage("Les réponses ont changé : rechargez la page.")
                .extracting(e -> ((GroupeInconnuException) e).code()).isEqualTo("GROUPE_INCONNU");
        assertThat(alice.statut()).isEqualTo(StatutCorrection.ACCEPTEE_PAR_MOTIF);
        assertThat(alice.pointsFinaux()).isEqualTo(1000);
    }

    @Test
    void un_groupe_non_tranche_garde_son_statut_et_compte_dans_le_reste_a_examiner() {
        CorrectionQuestion correction = correction();

        assertThat(correction.resteAExaminer()).isEqualTo(2);
        assertThat(correction.groupes()).extracting(GroupeReponses::statut).containsExactly(
                StatutCorrection.ACCEPTEE_PAR_MOTIF, StatutCorrection.A_EXAMINER, StatutCorrection.A_EXAMINER);
        assertThat(correction.groupes()).extracting(GroupeReponses::decision).containsOnlyNulls();
    }

    @Test
    void les_reponses_modifiees_sont_reliees_a_la_correction_de_leur_groupe() {
        CorrectionQuestion correction = correction();
        ResultatCorrection resultat = correction.appliquer(List.of(new DecisionGroupe("ldap", Decision.VALIDEE),
                new DecisionGroupe("smtp", Decision.REFUSEE)), ENSEIGNANT, MAINTENANT);

        resultat.lier(List.of(resultat.corrections().get(0).avecId(40L), resultat.corrections().get(1).avecId(41L)));

        assertThat(alice.idCorrection()).isEqualTo(40L);
        assertThat(bob.idCorrection()).isEqualTo(40L);
        assertThat(david.idCorrection()).isEqualTo(41L);
        assertThat(correction.groupes().get(2).decision()).isEqualTo(Decision.REFUSEE);
    }

    @Test
    void un_motif_teste_ne_propose_que_les_groupes_a_examiner_qu_il_accepte() {
        CorrectionQuestion correction = correction();

        assertThat(correction.groupesAcceptes(new Motif("ldap", ModeMotif.SIMPLE), CONTIENT))
                .containsExactly("annuaire ldap");
        assertThat(chloe.statut()).isEqualTo(StatutCorrection.A_EXAMINER);
    }

    @Test
    void un_motif_trop_long_ou_invalide_est_refuse() {
        CorrectionQuestion correction = correction();

        for (String motif : List.of("x".repeat(Motif.LONGUEUR_MAX + 1), "(", " ")) {
            assertThatThrownBy(() -> correction.groupesAcceptes(new Motif(motif, ModeMotif.REGEX), CONTIENT))
                    .isInstanceOf(MotifInvalideException.class)
                    .extracting(e -> ((MotifInvalideException) e).champ()).isEqualTo("motif");
        }
    }

    @Test
    void sans_decroissance_une_reponse_validee_vaut_les_points_maximum() {
        ReponseACorriger lente = reponse(1, "x", 29_000, 0, StatutCorrection.A_EXAMINER);
        GroupeReponses groupe = new GroupeReponses("x", "x", List.of(lente));

        groupe.trancher(Decision.VALIDEE, new Bareme(1500, false, false), 30_000);

        assertThat(lente.pointsFinaux()).isEqualTo(1500);
    }

    @Test
    void les_textes_d_etudiants_ne_sortent_pas_par_to_string() {
        CorrectionQuestion correction = correction();
        ResultatCorrection resultat = correction.appliquer(
                List.of(new DecisionGroupe("annuaire ldap", Decision.VALIDEE)), ENSEIGNANT, MAINTENANT);

        assertThat(resultat.toString()).doesNotContain("annuaire");
        assertThat(correction.groupes().toString()).doesNotContain("annuaire", "LDAP");
        assertThat(new DecisionGroupe("annuaire ldap", Decision.VALIDEE).toString()).doesNotContain("annuaire");
    }
}

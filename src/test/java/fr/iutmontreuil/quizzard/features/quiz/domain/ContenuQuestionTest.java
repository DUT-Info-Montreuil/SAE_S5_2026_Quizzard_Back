package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuLibre;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuQcm;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuRelier;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;

/** Règles de valeur du contenu d'une question (UC4) : bornes, doublons, cohérence type-liste et complétude. */
class ContenuQuestionTest {

    /** Une expression qui contient « ( » sans « ) » ne compile pas ; les autres oui. */
    private static final VerificateurMotif VERIFICATEUR = new VerificateurMotif() {
        @Override
        public boolean accepte(fr.iutmontreuil.quizzard.features.seance.domain.Motif motif, String texte) {
            return motif.motif().equals(texte);
        }

        @Override
        public boolean estValide(fr.iutmontreuil.quizzard.features.seance.domain.Motif motif) {
            return VerificateurMotif.super.estValide(motif)
                    && (motif.mode() == ModeMotif.SIMPLE || !motif.motif().contains("(")
                    || motif.motif().contains(")"));
        }
    };

    private static ContenuQuestion qcm(String enonce, List<PropositionSaisie> propositions) {
        return ContenuQuestion.creer(TypeQuestion.QCM, enonce, propositions, List.of(), List.of(), VERIFICATEUR);
    }

    private static ContenuQuestion relier(List<PaireSaisie> paires) {
        return ContenuQuestion.creer(TypeQuestion.POINTS_A_RELIER, "Reliez", List.of(), paires, List.of(),
                VERIFICATEUR);
    }

    private static ContenuQuestion libre(List<MotifSaisi> motifs) {
        return ContenuQuestion.creer(TypeQuestion.REPONSE_LIBRE, "Réponse ?", List.of(), List.of(), motifs,
                VERIFICATEUR);
    }

    private static void refuse(Runnable action, String champ) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ContenuInvalideException.class)
                .extracting(e -> ((ContenuInvalideException) e).champ())
                .isEqualTo(champ);
    }

    @Test
    void un_qcm_complet_est_fabrique_avec_ses_textes_nettoyes() {
        ContenuQuestion contenu = qcm("  Capitale ?  ", List.of(new PropositionSaisie(" Paris ", true),
                new PropositionSaisie("Lyon", false)));

        assertThat(contenu).isEqualTo(new ContenuQcm("Capitale ?", List.of(new PropositionSaisie("Paris", true),
                new PropositionSaisie("Lyon", false))));
        assertThat(contenu.completude().complete()).isTrue();
        assertThat(contenu.completude().manques()).isEmpty();
        assertThat(contenu.nbElements()).isEqualTo(2);
    }

    @Test
    void un_brouillon_est_accepte_et_dit_ce_qui_manque() {
        ContenuQuestion contenu = qcm("", List.of(new PropositionSaisie("Paris", false)));

        assertThat(contenu.completude().complete()).isFalse();
        assertThat(contenu.completude().manques()).containsExactly("Saisissez l'énoncé de la question.",
                "Ajoutez au moins 2 propositions.", "Cochez au moins une bonne réponse.");
        assertThat(qcm(null, List.of()).enonce()).isEmpty();
    }

    @Test
    void la_completude_depend_du_type() {
        assertThat(relier(List.of(new PaireSaisie("A", "1"))).completude().manques())
                .containsExactly("Ajoutez au moins 2 paires.");
        assertThat(relier(List.of(new PaireSaisie("A", "1"), new PaireSaisie("B", "2"))).completude().complete())
                .isTrue();
        assertThat(libre(List.of()).completude().manques()).containsExactly("Ajoutez au moins un motif de réponse.");
        assertThat(libre(List.of(new MotifSaisi("paris", ModeMotif.SIMPLE))).completude().complete()).isTrue();
    }

    @Test
    void un_enonce_trop_long_est_refuse() {
        refuse(() -> qcm("x".repeat(1001), List.of()), "enonce");
        assertThat(qcm("x".repeat(1000), List.of()).enonce()).hasSize(1000);
    }

    @Test
    void une_image_ne_peut_illustrer_qu_une_proposition() {
        List<PropositionSaisie> avecImage = List.of(new PropositionSaisie("A", true, 7L),
                new PropositionSaisie("B", false, 8L));
        assertThat(qcm("Q", avecImage)).isEqualTo(new ContenuQcm("Q", avecImage));
        assertThat(qcm("Q", avecImage)).isNotEqualTo(qcm("Q", List.of(new PropositionSaisie("A", true),
                new PropositionSaisie("B", false))));
        refuse(() -> qcm("Q", List.of(new PropositionSaisie("A", true, 7L), new PropositionSaisie("B", false, 7L))),
                "propositions[1].idImage");
    }

    @Test
    void une_proposition_a_du_texte_une_image_ou_les_deux() {
        ContenuQuestion contenu = qcm("Q", List.of(new PropositionSaisie("  ", true, 7L),
                new PropositionSaisie(null, false, 8L), new PropositionSaisie(" Texte et image ", false, 9L),
                new PropositionSaisie("Texte seul", false)));

        assertThat(contenu).isEqualTo(new ContenuQcm("Q", List.of(new PropositionSaisie("", true, 7L),
                new PropositionSaisie("", false, 8L), new PropositionSaisie("Texte et image", false, 9L),
                new PropositionSaisie("Texte seul", false))));
        assertThat(contenu.completude().complete()).isTrue();
        refuse(() -> qcm("Q", List.of(new PropositionSaisie(" ", true))), "propositions[0].libelle");
        refuse(() -> qcm("Q", List.of(new PropositionSaisie(null, true, null))), "propositions[0].libelle");
        refuse(() -> qcm("Q", List.of(new PropositionSaisie("x".repeat(501), true, 7L))), "propositions[0].libelle");
    }

    @Test
    void un_element_a_relier_a_du_texte_une_image_ou_les_deux() {
        ContenuQuestion contenu = relier(List.of(new PaireSaisie(" ", "France", 7L, null),
                new PaireSaisie(null, "Italie", 8L, null), new PaireSaisie("Espagne", null, null, 9L)));

        assertThat(contenu).isEqualTo(new ContenuRelier("Reliez", List.of(
                new PaireSaisie("", "France", 7L, null), new PaireSaisie("", "Italie", 8L, null),
                new PaireSaisie("Espagne", "", null, 9L))));
        assertThat(contenu.imagesDesReponses()).containsExactly(Map.entry("paires[0].idImageGauche", 7L),
                Map.entry("paires[1].idImageGauche", 8L), Map.entry("paires[2].idImageDroite", 9L));
        refuse(() -> relier(List.of(new PaireSaisie(" ", "France"))), "paires[0].elementGauche");
        refuse(() -> relier(List.of(new PaireSaisie("A", "B", 7L, 7L))), "paires[0].idImageDroite");
        refuse(() -> relier(List.of(new PaireSaisie("A", "B", 7L, null), new PaireSaisie("C", "D", null, 7L))),
                "paires[1].idImageDroite");
        // Deux éléments à image se distinguent par leur image : même texte accepté.
        assertThat(relier(List.of(new PaireSaisie("", "France", 7L, null), new PaireSaisie("", "Italie", 8L, null)))
                .nbElements()).isEqualTo(2);
    }

    @Test
    void les_images_des_reponses_se_remplacent_sans_toucher_au_reste() {
        ContenuQuestion qcm = qcm("Q", List.of(new PropositionSaisie("A", true, 7L), new PropositionSaisie("B", false)));
        assertThat(qcm.remplacerImages(Map.of(7L, 70L))).isEqualTo(new ContenuQcm("Q", List.of(
                new PropositionSaisie("A", true, 70L), new PropositionSaisie("B", false))));

        ContenuQuestion paires = relier(List.of(new PaireSaisie("A", "B", 7L, 8L)));
        assertThat(paires.remplacerImages(Map.of(8L, 80L)).imagesDesReponses().values())
                .containsExactly(7L, 80L);
    }

    @Test
    void les_propositions_sont_bornees_et_sans_doublon() {
        List<PropositionSaisie> onze = IntStream.range(0, 11)
                .mapToObj(i -> new PropositionSaisie("P" + i, i == 0)).toList();
        refuse(() -> qcm("Q", onze), "propositions[10]");
        refuse(() -> qcm("Q", List.of(new PropositionSaisie("A", true), new PropositionSaisie("  ", false))),
                "propositions[1].libelle");
        refuse(() -> qcm("Q", List.of(new PropositionSaisie("x".repeat(501), true))), "propositions[0].libelle");
        refuse(() -> qcm("Q", List.of(new PropositionSaisie("Paris", true), new PropositionSaisie("paris ", false))),
                "propositions[1].libelle");
    }

    @Test
    void les_paires_sont_bornees_et_sans_element_en_double() {
        refuse(() -> relier(IntStream.range(0, 11).mapToObj(i -> new PaireSaisie("G" + i, "D" + i)).toList()),
                "paires[10]");
        refuse(() -> relier(List.of(new PaireSaisie("A", "x".repeat(301)))), "paires[0].elementDroit");
        refuse(() -> relier(List.of(new PaireSaisie("A", "1"), new PaireSaisie("A", "2"))), "paires[1].elementGauche");
        refuse(() -> relier(List.of(new PaireSaisie("A", "1"), new PaireSaisie("B", "1"))), "paires[1].elementDroit");
    }

    @Test
    void les_motifs_sont_bornes_et_une_regex_doit_compiler() {
        refuse(() -> libre(IntStream.range(0, 21).mapToObj(i -> new MotifSaisi("m" + i, ModeMotif.SIMPLE))
                .toList()), "motifs[20]");
        refuse(() -> libre(List.of(new MotifSaisi("", ModeMotif.SIMPLE))), "motifs[0].motif");
        refuse(() -> libre(List.of(new MotifSaisi("x".repeat(501), ModeMotif.REGEX))), "motifs[0].motif");
        refuse(() -> libre(List.of(new MotifSaisi("a", ModeMotif.SIMPLE), new MotifSaisi("a", ModeMotif.SIMPLE))),
                "motifs[1].motif");

        assertThatThrownBy(() -> libre(List.of(new MotifSaisi("ok", ModeMotif.SIMPLE),
                new MotifSaisi("par(is", ModeMotif.REGEX))))
                .isInstanceOf(MotifInvalideException.class)
                .hasMessage("Ce motif n'est pas une expression régulière valide.")
                .extracting(e -> ((MotifInvalideException) e).champ())
                .isEqualTo("motifs[1].motif");
        assertThat(libre(List.of(new MotifSaisi("par(is)?", ModeMotif.REGEX)))).isInstanceOf(ContenuLibre.class);
    }

    @Test
    void seule_la_liste_du_type_choisi_est_acceptee() {
        refuse(() -> ContenuQuestion.creer(TypeQuestion.QCM, "Q", List.of(), List.of(new PaireSaisie("A", "1")),
                List.of(), VERIFICATEUR), "paires");
        refuse(() -> ContenuQuestion.creer(TypeQuestion.REPONSE_LIBRE, "Q", List.of(new PropositionSaisie("A", true)),
                List.of(), List.of(), VERIFICATEUR), "propositions");
        refuse(() -> ContenuQuestion.creer(TypeQuestion.POINTS_A_RELIER, "Q", List.of(), List.of(),
                List.of(new MotifSaisi("a", ModeMotif.SIMPLE)), VERIFICATEUR), "motifs");
        assertThat(ContenuQuestion.creer(TypeQuestion.QCM, "Q", null, null, null, VERIFICATEUR))
                .isEqualTo(new ContenuQcm("Q", List.of()));
    }
}

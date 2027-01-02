package fr.iutmontreuil.quizzard.features.cours.domain;

import static fr.iutmontreuil.quizzard.features.cours.domain.EtatProposition.A_VERIFIER;
import static fr.iutmontreuil.quizzard.features.cours.domain.EtatProposition.DEPLACEE;
import static fr.iutmontreuil.quizzard.features.cours.domain.EtatProposition.INCHANGEE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

/** Recherche de la nouvelle position des pages insérées (UC6), sans fichier : les textes sont donnés. */
class ReapplicationQuizTest {

    @Test
    void l_exemple_du_dossier_donne_une_page_deplacee_et_deux_a_verifier() {
        // v2 de 20 pages ; v3 : une page ajoutée après la page 3, pages 12 et 20 supprimées.
        List<String> v2 = IntStream.rangeClosed(1, 20).mapToObj(n -> page("sujet" + lettres(n), n)).toList();
        List<String> v3 = new ArrayList<>(v2);
        v3.remove(19);
        v3.remove(11);
        v3.add(3, page("ajoutee", 4));

        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(quiz(5, 0, 88L), classement(12, 0, 4L),
                quiz(20, 0, 89L)), v2, v3, 19))).containsExactly(
                tuple(6, 0, 5, DEPLACEE, 88L, null),
                tuple(12, 0, 12, A_VERIFIER, null, 4L),
                tuple(19, 0, 20, A_VERIFIER, 89L, null));
    }

    @Test
    void le_numero_de_diapositive_et_les_majuscules_ne_comptent_pas() {
        List<String> ancien = List.of(page("adressage", 1));
        List<String> nouveau = List.of("Sommaire", page("adressage", 2).toUpperCase() + " 2/17");

        assertThat(emplacements(proposer(quiz(1, 0, 1L), ancien, nouveau)))
                .containsExactly(tuple(2, 0, 1, DEPLACEE, 1L, null));
    }

    @Test
    void la_ressemblance_doit_atteindre_80_pour_cent() {
        List<String> ancien = List.of("alpha beta gamma delta epsilon");

        assertThat(emplacements(proposer(quiz(1, 0, 1L), ancien, List.of("rien", "alpha beta gamma delta"))))
                .containsExactly(tuple(2, 0, 1, DEPLACEE, 1L, null));
        assertThat(emplacements(proposer(quiz(1, 0, 1L), ancien, List.of("rien", "alpha beta gamma"))))
                .containsExactly(tuple(1, 0, 1, A_VERIFIER, 1L, null));
    }

    @Test
    void la_meilleure_page_l_emporte_sur_la_page_d_origine() {
        List<String> ancien = List.of("alpha beta gamma delta epsilon");

        assertThat(emplacements(proposer(quiz(1, 0, 1L), ancien,
                List.of("alpha beta gamma delta", "alpha beta gamma delta epsilon"))))
                .containsExactly(tuple(2, 0, 1, DEPLACEE, 1L, null));
    }

    @Test
    void a_egalite_la_page_d_origine_est_gardee_sinon_la_plus_proche_est_a_verifier() {
        String repetee = page("repetee", 0);
        List<String> ancien = List.of("a", "b", repetee, "d", "e", "f");

        assertThat(emplacements(proposer(quiz(3, 0, 1L), ancien,
                List.of(repetee, "b", repetee, repetee)))).containsExactly(tuple(3, 0, 3, INCHANGEE, 1L, null));
        assertThat(emplacements(proposer(quiz(3, 0, 1L), ancien,
                List.of(repetee, "b", "c", repetee, "e", repetee))))
                .containsExactly(tuple(4, 0, 3, A_VERIFIER, 1L, null));
    }

    @Test
    void une_page_avec_trop_peu_de_mots_garde_sa_position_a_verifier() {
        for (String texte : List.of("", "Merci de votre attention", "1 2 3 4 5 6 7", "oui oui oui oui oui oui")) {
            assertThat(emplacements(proposer(quiz(1, 0, 1L), List.of(texte), List.of(texte, texte))))
                    .containsExactly(tuple(1, 0, 1, A_VERIFIER, 1L, null));
        }
    }

    @Test
    void avant_la_premiere_page_la_position_ne_change_pas_meme_sans_texte() {
        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(quiz(0, 0, 1L), quiz(0, 1, 2L)), List.of(),
                List.of(), 3))).containsExactly(tuple(0, 0, 0, INCHANGEE, 1L, null),
                tuple(0, 1, 0, INCHANGEE, 2L, null));
    }

    @Test
    void un_nouveau_pdf_illisible_garde_les_positions_a_verifier_dans_les_bornes() {
        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(quiz(2, 0, 1L), quiz(9, 0, 2L)),
                IntStream.range(0, 9).mapToObj(n -> page("sujet", n)).toList(), List.of(), 4)))
                .containsExactly(tuple(2, 0, 2, A_VERIFIER, 1L, null), tuple(4, 0, 9, A_VERIFIER, 2L, null));
    }

    @Test
    void le_repere_enregistre_ne_sert_que_si_l_ancien_pdf_est_illisible() {
        PageAReappliquer page = new PageAReappliquer(1, 0, page("enregistre", 1), false, 1L, null);
        List<String> nouveau = List.of(page("relu", 1), page("enregistre", 2));

        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(page), List.of(), nouveau, 2)))
                .containsExactly(tuple(2, 0, 1, DEPLACEE, 1L, null));
        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(page), List.of(page("relu", 1)), nouveau, 2)))
                .containsExactly(tuple(1, 0, 1, INCHANGEE, 1L, null));
    }

    @Test
    void une_page_encore_a_verifier_le_reste_meme_retrouvee() {
        PageAReappliquer page = new PageAReappliquer(1, 0, null, true, 1L, null);

        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(page), List.of(page("sujet", 1)),
                List.of("ajout", page("sujet", 2)), 2))).containsExactly(tuple(2, 0, 1, A_VERIFIER, 1L, null));
    }

    @Test
    void les_pages_au_meme_endroit_gardent_leur_ordre_avec_des_rangs_consecutifs() {
        // Pages 2 et 3 supprimées : leurs quiz et celui de la page 4, devenue la page 2, arrivent au même endroit.
        List<String> ancien = List.of(page("un", 1), page("deux", 2), page("trois", 3), page("quatre", 4));
        List<String> nouveau = List.of(page("un", 1), page("quatre", 2));

        assertThat(emplacements(ReapplicationQuiz.proposer(List.of(quiz(2, 0, 20L), quiz(2, 1, 21L), quiz(3, 0, 30L),
                quiz(4, 0, 40L)), ancien, nouveau, 2))).containsExactly(
                tuple(2, 0, 2, A_VERIFIER, 20L, null),
                tuple(2, 1, 2, A_VERIFIER, 21L, null),
                tuple(2, 2, 3, A_VERIFIER, 30L, null),
                tuple(2, 3, 4, DEPLACEE, 40L, null));
    }

    @Test
    void chaque_page_recoit_le_repere_de_sa_nouvelle_page() {
        String longue = "début " + "mot ".repeat(200) + "fin";
        List<PageProposee> proposees = ReapplicationQuiz.proposer(List.of(quiz(0, 0, 1L), quiz(1, 0, 2L),
                quiz(2, 0, 3L)), List.of(), List.of(longue, "  "), 2);

        assertThat(proposees.get(0).repereTexte()).startsWith("début").hasSizeLessThanOrEqualTo(300);
        assertThat(proposees.get(1).repereTexte()).endsWith("fin").hasSizeBetween(290, 300);
        assertThat(proposees.get(2).repereTexte()).isNull();
    }

    @Test
    void un_repere_ne_contient_rien_que_la_base_refuse() {
        // Caractère nul, demi-codet isolé, et coupe à 300 au milieu d'un caractère hors du plan de base.
        assertThat(RepereTexte.deLaPage("a\0b\uD83Dc\n\td").texte()).isEqualTo("a b c d");
        String repere = RepereTexte.deLaPage("x" + "😀".repeat(301)).texte();
        assertThat(repere).isEqualTo("😀".repeat(300));
    }

    private static List<PageProposee> proposer(PageAReappliquer page, List<String> ancien, List<String> nouveau) {
        return ReapplicationQuiz.proposer(List.of(page), ancien, nouveau, nouveau.size());
    }

    private static List<Tuple> emplacements(List<PageProposee> pages) {
        return pages.stream().map(p -> tuple(p.numeroPage(), p.ordre(), p.numeroPagePrecedent(), p.etat(),
                p.idQuestion(), p.idClassement())).toList();
    }

    private static PageAReappliquer quiz(int numeroPage, int ordre, Long idQuestion) {
        return new PageAReappliquer(numeroPage, ordre, null, false, idQuestion, null);
    }

    private static PageAReappliquer classement(int numeroPage, int ordre, Long idClassement) {
        return new PageAReappliquer(numeroPage, ordre, null, false, null, idClassement);
    }

    /** Diapositive de 6 mots propres à son sujet, avec son numéro. */
    private static String page(String sujet, int numero) {
        return IntStream.range(0, 6).mapToObj(i -> sujet + lettres(i)).collect(Collectors.joining(" ")) + " " + numero;
    }

    private static String lettres(int n) {
        return String.valueOf((char) ('a' + n));
    }
}

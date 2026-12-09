package fr.iutmontreuil.quizzard.features.seance.application;

import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.libre;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.qcm;
import static fr.iutmontreuil.quizzard.features.seance.domain.FabriqueLancement.relier;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.application.dto.CorrectionQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionProjetee;
import fr.iutmontreuil.quizzard.features.seance.application.dto.QuestionProjetee.Element;
import fr.iutmontreuil.quizzard.features.seance.application.dto.RepartitionReponses;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionDeSeance;

class QuestionProjeteeTest {

    private static final long GRAINE = DoublesLancement.GRAINE;

    private static QuestionProjetee projeter(QuestionDeSeance question) {
        return QuestionProjetee.de(question, 1, null, ImagesQuestion.AUCUNE, GRAINE);
    }

    @Test
    void un_qcm_projete_ne_contient_que_les_libelles_et_le_choix_multiple() {
        QuestionProjetee projetee = projeter(qcm(7, 3));

        assertThat(projetee.propositions()).containsExactly(new Element(70L, "LDAP"), new Element(71L, "SMTP"));
        assertThat(projetee.choixMultiple()).isFalse();
        assertThat(projetee.elementsGauche()).isEmpty();
    }

    @Test
    void les_elements_a_relier_sont_designes_par_leur_place_dans_la_colonne_melangee_avec_la_graine() {
        QuestionProjetee projetee = projeter(relier(42, 3));
        ElementsARelier elements = ElementsARelier.melanger(List.of(1L, 2L, 3L, 4L), GRAINE);
        Map<Long, String> gauches = Map.of(1L, "80", 2L, "53", 3L, "22", 4L, "25");
        Map<Long, String> droites = Map.of(1L, "HTTP", 2L, "DNS", 3L, "SSH", 4L, "SMTP");

        // Les identifiants sont 1, 2, 3, 4 dans l'ordre d'affichage : ils ne disent rien des paires.
        assertThat(projetee.elementsGauche()).extracting(Element::id).containsExactly(1L, 2L, 3L, 4L);
        assertThat(projetee.elementsDroite()).extracting(Element::id).containsExactly(1L, 2L, 3L, 4L);
        assertThat(projetee.elementsGauche()).extracting(Element::libelle)
                .containsExactlyElementsOf(elements.ordreGauche().stream().map(gauches::get).toList());
        assertThat(projetee.elementsDroite()).extracting(Element::libelle)
                .containsExactlyElementsOf(elements.ordreDroite().stream().map(droites::get).toList());
        assertThat(projetee.propositions()).isEmpty();
    }

    @Test
    void la_correction_relie_les_identifiants_d_elements_que_les_etudiants_ont_vus() {
        QuestionProjetee projetee = projeter(relier(42, 3));
        CorrectionQuestion correction = CorrectionQuestion.de(relier(42, 3), 1, new RepartitionReponses(0, Map.of()),
                GRAINE);
        Map<Long, String> gauche = projetee.elementsGauche().stream()
                .collect(Collectors.toMap(Element::id, Element::libelle));
        Map<Long, String> droite = projetee.elementsDroite().stream()
                .collect(Collectors.toMap(Element::id, Element::libelle));
        Map<String, String> attendu = Map.of("80", "HTTP", "53", "DNS", "22", "SSH", "25", "SMTP");

        assertThat(correction.paires()).hasSize(4).allSatisfy(a -> {
            assertThat(gauche.get(a.gauche())).isEqualTo(a.libelleGauche());
            assertThat(droite.get(a.droite())).isEqualTo(a.libelleDroite());
            assertThat(attendu.get(a.libelleGauche())).isEqualTo(a.libelleDroite());
        });
        assertThat(correction.paires()).extracting(CorrectionQuestion.Association::gauche)
                .containsExactly(1L, 2L, 3L, 4L);
    }

    @Test
    void une_reponse_libre_ne_montre_aucun_motif() {
        QuestionProjetee projetee = projeter(libre(5, 3));

        assertThat(projetee.toString()).doesNotContain("https").doesNotContain("tls");
    }

    @Test
    void la_correction_montre_les_motifs_simples_mais_pas_les_expressions_regulieres() {
        CorrectionQuestion correction = CorrectionQuestion.de(libre(5, 3), 1, new RepartitionReponses(2, Map.of()),
                GRAINE);

        assertThat(correction.reponsesAcceptees()).containsExactly("https");
        assertThat(correction.total()).isEqualTo(2);
        assertThat(CorrectionQuestion.bonneReponseEnTexte(libre(5, 3))).containsExactly("https");
        assertThat(CorrectionQuestion.bonneReponseEnTexte(relier(1, 3))).first().isEqualTo("80 → HTTP");
    }
}

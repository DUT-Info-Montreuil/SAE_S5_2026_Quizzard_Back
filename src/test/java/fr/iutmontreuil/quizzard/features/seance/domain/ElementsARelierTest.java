package fr.iutmontreuil.quizzard.features.seance.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

/** Colonnes à relier : identifiants opaques, même ordre pour une même graine, paires retrouvées par le serveur. */
class ElementsARelierTest {

    private static final List<Long> PAIRES = List.of(103L, 101L, 104L, 102L);

    @Test
    void une_meme_graine_donne_le_meme_ordre_quel_que_soit_l_ordre_des_paires() {
        ElementsARelier un = ElementsARelier.melanger(PAIRES, 7L);
        ElementsARelier deux = ElementsARelier.melanger(List.of(101L, 102L, 103L, 104L), 7L);

        assertThat(un.ordreGauche()).containsExactlyElementsOf(deux.ordreGauche());
        assertThat(un.ordreDroite()).containsExactlyElementsOf(deux.ordreDroite());
        assertThat(un.ordreGauche()).containsExactlyInAnyOrderElementsOf(PAIRES);
    }

    @Test
    void la_graine_change_l_ordre() {
        List<Long> dix = LongStream.rangeClosed(1, 10).boxed().toList();
        assertThat(ElementsARelier.melanger(dix, 1L).ordreGauche())
                .isNotEqualTo(ElementsARelier.melanger(dix, 2L).ordreGauche());
    }

    @Test
    void chaque_element_est_designe_par_sa_place_et_le_lien_retrouve_sa_paire() {
        ElementsARelier elements = ElementsARelier.melanger(PAIRES, 7L);

        for (Long idPaire : PAIRES) {
            long gauche = elements.idGauche(idPaire);
            long droite = elements.idDroite(idPaire);
            assertThat(gauche).isBetween(1L, 4L);
            assertThat(elements.ordreGauche().get((int) gauche - 1)).isEqualTo(idPaire);
            assertThat(elements.versPaires(new Lien(gauche, droite))).isEqualTo(new Lien(idPaire, idPaire));
            assertThat(elements.versPaires(new Lien(gauche, droite)).estJuste()).isTrue();
        }
    }

    @Test
    void un_element_inconnu_ne_designe_aucune_paire() {
        ElementsARelier elements = ElementsARelier.melanger(PAIRES, 7L);

        assertThat(elements.paireGauche(0L)).isNull();
        assertThat(elements.paireGauche(5L)).isNull();
        assertThat(elements.paireDroite(null)).isNull();
        assertThat(elements.paireDroite(101L)).isNull();
        assertThat(elements.versPaires(new Lien(1L, 9L))).isEqualTo(new Lien(elements.paireGauche(1L), null));
        assertThat(elements.versPaires(null)).isNull();
    }
}

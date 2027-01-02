package fr.iutmontreuil.quizzard.features.administration.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RegleOrphelinsTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-18T10:00:00Z");
    private static final Instant ANCIEN = ilYA(Duration.ofHours(25));

    private static Instant ilYA(Duration duree) {
        return MAINTENANT.minus(duree);
    }

    private static List<FichierOrphelin> orphelins(List<FichierDisque> fichiers, Set<String> connus,
                                                   List<ImageLibre> images) {
        return RegleOrphelins.orphelins(fichiers, connus, images, MAINTENANT);
    }

    @Test
    void un_fichier_qu_aucune_ligne_ne_designe_est_orphelin() {
        List<FichierDisque> fichiers = List.of(new FichierDisque("cours/connu.pdf", 10, ANCIEN),
                new FichierDisque("cours/inconnu.pdf", 20, ANCIEN));

        assertThat(orphelins(fichiers, Set.of("cours/connu.pdf"), List.of()))
                .extracting(FichierOrphelin::nom).containsExactly("inconnu.pdf");
    }

    @Test
    void un_fichier_reste_dans_temporaire_est_orphelin_avec_un_identifiant_opaque() {
        List<FichierDisque> fichiers = List.of(new FichierDisque("temporaire/import-482913.pdf", 432, ANCIEN));

        // Identifiant donné en exemple par le dossier de conception (§5.1.17).
        assertThat(orphelins(fichiers, Set.of(), List.of())).containsExactly(new FichierOrphelin(
                "f-dGVtcG9yYWlyZS9pbXBvcnQtNDgyOTEzLnBkZg", "import-482913.pdf", 432, ANCIEN));
    }

    @Test
    void une_image_libre_est_listee_une_seule_fois_meme_si_son_fichier_est_sur_le_disque() {
        List<FichierDisque> fichiers = List.of(new FichierDisque("images/libre.png", 5, ANCIEN));
        List<ImageLibre> images = List.of(new ImageLibre(7L, "images/libre.png", 5, ANCIEN));

        assertThat(orphelins(fichiers, Set.of("images/libre.png"), images))
                .containsExactly(new FichierOrphelin("i-7", "libre.png", 5, ANCIEN));
    }

    @Test
    void rien_n_est_orphelin_avant_24_heures() {
        Instant recent = ilYA(Duration.ofHours(23));
        List<FichierDisque> fichiers = List.of(new FichierDisque("cours/recent.pdf", 1, recent));
        List<ImageLibre> images = List.of(new ImageLibre(1L, "images/23h.png", 1, recent),
                new ImageLibre(2L, "images/24h.png", 1, ilYA(Duration.ofHours(24))),
                new ImageLibre(3L, "images/25h.png", 1, ANCIEN));

        assertThat(orphelins(fichiers, Set.of(), images))
                .extracting(FichierOrphelin::idFichier).containsExactly("i-2", "i-3");
    }

    @Test
    void les_orphelins_vont_du_plus_volumineux_au_plus_leger_fichiers_et_images_melanges() {
        List<FichierDisque> fichiers = List.of(new FichierDisque("cours/petit.pdf", 1, ANCIEN),
                new FichierDisque("cours/gros.pdf", 100, ANCIEN));
        List<ImageLibre> images = List.of(new ImageLibre(1L, "images/moyenne.png", 50, ANCIEN));

        assertThat(orphelins(fichiers, Set.of(), images))
                .extracting(FichierOrphelin::nom).containsExactly("gros.pdf", "moyenne.png", "petit.pdf");
    }
}

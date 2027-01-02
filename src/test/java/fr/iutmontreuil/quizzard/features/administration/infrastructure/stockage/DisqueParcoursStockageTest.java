package fr.iutmontreuil.quizzard.features.administration.infrastructure.stockage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThatCode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import fr.iutmontreuil.quizzard.features.administration.domain.FichierDisque;
import fr.iutmontreuil.quizzard.features.administration.domain.Volume;
import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;

class DisqueParcoursStockageTest {

    private static final Instant DATE = Instant.parse("2026-12-01T08:00:00Z");

    @TempDir
    Path base;

    private DisqueParcoursStockage parcours(Path dossier) {
        return new DisqueParcoursStockage(dossier.toString());
    }

    private static void ecrire(Path fichier, int taille) throws Exception {
        Files.createDirectories(fichier.getParent());
        Files.write(fichier, new byte[taille]);
        Files.setLastModifiedTime(fichier, FileTime.from(DATE));
    }

    @Test
    void les_sous_dossiers_sont_lus_et_les_chemins_ont_la_forme_de_la_base() throws Exception {
        ecrire(base.resolve("cours/a.pdf"), 3);
        ecrire(base.resolve("temporaire/import-1.pdf"), 5);

        assertThat(parcours(base).fichiers()).containsExactlyInAnyOrder(
                new FichierDisque("cours/a.pdf", 3, DATE), new FichierDisque("temporaire/import-1.pdf", 5, DATE));
    }

    @Test
    void un_lien_symbolique_n_est_pas_suivi() throws Exception {
        Path dossier = base.resolve("stockage");
        ecrire(dossier.resolve("cours/a.pdf"), 3);
        ecrire(base.resolve("ailleurs/secret.pdf"), 3);
        // Créer un lien demande un droit particulier sous Windows.
        assumeThatCode(() -> Files.createSymbolicLink(dossier.resolve("lien"), base.resolve("ailleurs")))
                .doesNotThrowAnyException();

        assertThat(parcours(dossier).fichiers()).extracting(FichierDisque::chemin).containsExactly("cours/a.pdf");
    }

    @Test
    void sans_import_le_dossier_est_cree_et_vide() {
        Path dossier = base.resolve("neuf");

        assertThat(parcours(dossier).fichiers()).isEmpty();
        Volume volume = parcours(dossier).volume();
        assertThat(volume.totalOctets()).isPositive();
        assertThat(volume.utiliseOctets()).isBetween(0L, volume.totalOctets());
    }

    @Test
    void un_dossier_illisible_est_une_panne_du_stockage() throws Exception {
        Path fichier = Files.createFile(base.resolve("pas-un-dossier"));

        assertThatThrownBy(() -> parcours(fichier).fichiers()).isInstanceOf(StockageFichierException.class);
        assertThatThrownBy(() -> parcours(fichier).volume()).isInstanceOf(StockageFichierException.class);
    }
}

package fr.iutmontreuil.quizzard.features.cours.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import fr.iutmontreuil.quizzard.features.cours.PdfDeTest;

@ExtendWith(OutputCaptureExtension.class)
class PdfBoxExtracteurTexteTest {

    private final PdfBoxExtracteurTexte extracteur = new PdfBoxExtracteurTexte();

    @TempDir
    Path dossier;

    @Test
    void chaque_page_donne_son_texte_vide_si_elle_n_en_a_pas() throws IOException {
        assertThat(extracteur.textesDesPages(fichier(PdfDeTest.avecTextes("Réseaux et protocoles", "", "Fin"))))
                .containsExactly("Réseaux et protocoles", "", "Fin");
        assertThat(extracteur.textesDesPages(fichier(PdfDeTest.pages(2)))).containsExactly("", "");
    }

    @Test
    void un_fichier_illisible_ou_absent_donne_une_liste_vide_sans_etre_cite(CapturedOutput logs) throws IOException {
        assertThat(extracteur.textesDesPages(fichier(PdfDeTest.corrompu("n'importe quoi")))).isEmpty();
        assertThat(extracteur.textesDesPages(dossier.resolve("fichier-absent.pdf"))).isEmpty();

        assertThat(logs.getOut()).contains("texte_pdf_illisible").doesNotContain("fichier-absent");
    }

    private Path fichier(byte[] contenu) throws IOException {
        return Files.write(Files.createTempFile(dossier, "cours", ".pdf"), contenu);
    }
}

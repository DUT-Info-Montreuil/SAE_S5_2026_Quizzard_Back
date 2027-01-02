package fr.iutmontreuil.quizzard.features.cours.infrastructure.pdf;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.cours.application.port.ExtracteurTextePdf;

/** Texte d'un PDF avec PDFBox, page par page, avec un cache sur disque comme {@link PdfBoxAnalyseurPdf}. */
@Component
class PdfBoxExtracteurTexte implements ExtracteurTextePdf {

    private static final Logger journal = LoggerFactory.getLogger("metier");

    @Override
    public List<String> textesDesPages(Path chemin) {
        try (PDDocument document = Loader.loadPDF(chemin.toFile(), IOUtils.createTempFileOnlyStreamCache())) {
            PDFTextStripper lecteur = new PDFTextStripper();
            List<String> textes = new ArrayList<>();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                lecteur.setStartPage(page);
                lecteur.setEndPage(page);
                textes.add(lecteur.getText(document).strip());
            }
            return textes;
        } catch (IOException | RuntimeException | StackOverflowError e) {
            // Le message de l'exception peut citer le fichier : seul son type est journalisé.
            journal.atWarn().addKeyValue("exception", e.getClass().getSimpleName()).log("texte_pdf_illisible");
            return List.of();
        }
    }
}

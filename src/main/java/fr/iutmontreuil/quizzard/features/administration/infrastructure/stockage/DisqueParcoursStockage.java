package fr.iutmontreuil.quizzard.features.administration.infrastructure.stockage;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.administration.application.port.ParcoursStockage;
import fr.iutmontreuil.quizzard.features.administration.domain.FichierDisque;
import fr.iutmontreuil.quizzard.features.administration.domain.Volume;
import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;

/** Dossier {@code quizzard.stockage.dossier} (variable {@code STOCKAGE_DOSSIER}), lu sur le disque du serveur. */
@Component
class DisqueParcoursStockage implements ParcoursStockage {

    private final Path dossier;

    DisqueParcoursStockage(@Value("${quizzard.stockage.dossier}") String dossier) {
        this.dossier = Path.of(dossier).toAbsolutePath().normalize();
    }

    @Override
    public Volume volume() {
        try {
            FileStore disque = Files.getFileStore(racine());
            long total = disque.getTotalSpace();
            return new Volume(total, total - disque.getUsableSpace());
        } catch (IOException e) {
            throw new StockageFichierException("Lecture du disque de stockage impossible.", e);
        }
    }

    @Override
    public List<FichierDisque> fichiers() {
        List<FichierDisque> fichiers = new ArrayList<>();
        try {
            Path racine = racine();
            Files.walkFileTree(racine, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path fichier, BasicFileAttributes attributs) {
                    // Un lien symbolique n'est pas suivi : il arrive ici sans être un fichier ordinaire.
                    if (attributs.isRegularFile()) {
                        String chemin = racine.relativize(fichier).toString().replace(File.separatorChar, '/');
                        fichiers.add(new FichierDisque(chemin, attributs.size(),
                                attributs.lastModifiedTime().toInstant()));
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path fichier, IOException e) throws IOException {
                    if (e instanceof NoSuchFileException) {
                        return FileVisitResult.CONTINUE;
                    }
                    throw e;
                }
            });
        } catch (IOException e) {
            throw new StockageFichierException("Lecture du dossier de stockage impossible.", e);
        }
        return fichiers;
    }

    /**
     * Le dossier est créé s'il manque, comme au premier import : sur une installation neuve, E12 s'ouvre quand même. Le
     * chemin réel est nécessaire au parcours, qui ne suivrait pas un dossier de stockage désigné par un lien.
     */
    private Path racine() throws IOException {
        return Files.createDirectories(dossier).toRealPath();
    }
}

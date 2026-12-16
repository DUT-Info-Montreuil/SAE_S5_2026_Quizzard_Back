package fr.iutmontreuil.quizzard.features.quiz.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;
import fr.iutmontreuil.quizzard.features.cours.application.dto.FichierTemporaire;
import fr.iutmontreuil.quizzard.features.cours.application.port.StockageFichiers;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ImagePreparee;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.TeleverserImageDto;
import fr.iutmontreuil.quizzard.features.quiz.application.port.ImageRepository;
import fr.iutmontreuil.quizzard.features.quiz.application.port.TraitementImages;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageIllisibleException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageTropVolumineuseException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageTypeInvalideException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;
import fr.iutmontreuil.quizzard.shared.domain.ExceptionMetier;

/**
 * UC4, téléversement d'une image : écrit le fichier dans un fichier temporaire, contrôle sa taille et son type réel,
 * le réduit, le range hors de l'espace public et enregistre l'image sans question. Tout ou rien : l'annulation de la
 * transaction supprime le fichier rangé, et les fichiers temporaires sont supprimés dans tous les cas.
 * <p>
 * Import de fichier, donc action sensible : {@code image_televersee} est écrite dans {@code journal_evenement}
 * seulement si le téléversement réussit ; un fichier refusé n'est tracé que dans les logs.
 */
@Service
public class TeleverserImageUseCase {

    private final StockageFichiers stockage;
    private final TraitementImages traitement;
    private final ImageRepository images;
    private final JournalEvenements journal;
    private final Clock horloge;

    public TeleverserImageUseCase(StockageFichiers stockage, TraitementImages traitement, ImageRepository images,
                                  JournalEvenements journal, Clock horloge) {
        this.stockage = stockage;
        this.traitement = traitement;
        this.images = images;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @return l'image créée, orpheline jusqu'à l'enregistrement du contenu d'une question
     * @throws ImageTropVolumineuseException fichier de plus de 2 Mo (413)
     * @throws ImageTypeInvalideException    type réel autre que PNG, JPEG ou WebP (415)
     * @throws ImageIllisibleException       fichier vide, corrompu ou sans dimensions (422)
     * @throws StockageFichierException      disque en panne (500)
     */
    @Transactional
    public Image executer(TeleverserImageDto dto) {
        FichierTemporaire recu = stockage.ecrireTemporaire(dto.contenu());
        ImagePreparee preparee = null;
        try {
            Image.controler(recu.tailleOctets());
            preparee = traitement.preparer(recu);

            String chemin = "images/" + UUID.randomUUID() + extension(preparee.typeMime());
            stockage.deplacer(new FichierTemporaire(preparee.fichier(), preparee.tailleOctets(),
                    preparee.empreinte()), chemin);
            LocalDateTime maintenant = LocalDateTime.now(horloge).truncatedTo(ChronoUnit.MILLIS);
            Image enregistree = images.enregistrer(Image.nouvelle(dto.idEnseignant(), dto.nomFichier(), chemin,
                    preparee.typeMime(), preparee.tailleOctets(), preparee.largeur(), preparee.hauteur(),
                    preparee.empreinte(), maintenant));

            Map<String, Object> champs = new LinkedHashMap<>();
            champs.put("cible", enregistree.idImage());
            champs.put("typeMime", enregistree.typeMime());
            champs.put("tailleOctets", enregistree.tailleOctets());
            journal.actionSensible("image_televersee", champs);
            return enregistree;
        } catch (ExceptionMetier refus) {
            Map<String, Object> champs = new LinkedHashMap<>();
            champs.put("code", refus.code());
            champs.put("tailleOctets", recu.tailleOctets());
            journal.regleRefusee("image_refusee", champs);
            throw refus;
        } finally {
            stockage.supprimer(recu.chemin());
            if (preparee != null && !preparee.fichier().equals(recu.chemin())) {
                stockage.supprimer(preparee.fichier());
            }
        }
    }

    private static String extension(String typeMime) {
        return switch (typeMime) {
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException("type d'image inattendu : " + typeMime);
        };
    }
}

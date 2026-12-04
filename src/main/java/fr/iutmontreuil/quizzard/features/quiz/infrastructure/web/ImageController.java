package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;
import fr.iutmontreuil.quizzard.features.quiz.application.LireImageUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.TeleverserImageUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ImageAServir;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.TeleverserImageDto;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * Images des questions (UC4, élément 18 de E3) : téléverser une image dès son dépôt, puis la relire pour l'aperçu.
 * Réservé à l'enseignant connecté, lu dans la session ; une image n'est jamais servie en accès direct.
 */
@RestController
class ImageController {

    private final TeleverserImageUseCase televerserImage;
    private final LireImageUseCase lireImage;
    private final EnseignantConnecte enseignantConnecte;

    ImageController(TeleverserImageUseCase televerserImage, LireImageUseCase lireImage,
                    EnseignantConnecte enseignantConnecte) {
        this.televerserImage = televerserImage;
        this.lireImage = lireImage;
        this.enseignantConnecte = enseignantConnecte;
    }

    /** {@code 201} avec l'image créée, orpheline jusqu'à l'enregistrement du contenu de la question. */
    @PostMapping(path = "/api/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ImageResponse> televerser(@RequestPart("fichier") MultipartFile fichier) {
        Long idEnseignant = enseignantConnecte.idEnseignant();
        try (InputStream contenu = fichier.getInputStream()) {
            Image image = televerserImage.executer(new TeleverserImageDto(contenu, fichier.getOriginalFilename(),
                    idEnseignant));
            return ResponseEntity.created(URI.create(ContenuQuestionMapper.url(image.idImage())))
                    .body(ContenuQuestionMapper.versReponse(image));
        } catch (IOException e) {
            throw new StockageFichierException("Lecture du fichier reçu impossible.", e);
        }
    }

    /** Le fichier de l'image, avec son type réel, pour l'aperçu de E3 ; cache privé du navigateur seulement. */
    @GetMapping("/api/images/{idImage}")
    ResponseEntity<Resource> lire(@PathVariable Long idImage) {
        ImageAServir image = lireImage.executer(idImage, enseignantConnecte.idEnseignant());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.typeMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.empty().cachePrivate())
                .body(new FileSystemResource(image.fichier()));
    }
}

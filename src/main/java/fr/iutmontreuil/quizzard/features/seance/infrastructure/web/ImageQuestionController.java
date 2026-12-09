package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import java.time.Duration;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.seance.application.ServirImageQuestionUseCase;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageAServirEtudiant;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion.Cote;

/**
 * Image de la question ouverte (ticket 146), pour les téléphones des étudiants et l'écran projeté. Route publique,
 * sans jeton de participant (voir {@link ServirImageQuestionUseCase}).
 */
@RestController
class ImageQuestionController {

    private final ServirImageQuestionUseCase servirImage;

    ImageQuestionController(ServirImageQuestionUseCase servirImage) {
        this.servirImage = servirImage;
    }

    /**
     * Le fichier de l'image avec son type réel. L'adresse contient l'identifiant de la question : le navigateur peut
     * donc garder l'image pendant la question sans risque de la confondre avec celle d'une autre.
     */
    @GetMapping("/api/public/sessions/{codeAcces}/questions/{idQuestion}/image")
    ResponseEntity<Resource> lire(@PathVariable String codeAcces, @PathVariable Long idQuestion) {
        return fichier(servirImage.executer(codeAcces, idQuestion));
    }

    /**
     * L'image d'un élément de gauche « points à relier » (ticket 145), désigné par son {@code id} dans la question
     * (sa place dans la colonne), avec les mêmes règles.
     */
    @GetMapping("/api/public/sessions/{codeAcces}/questions/{idQuestion}/elements-gauche/{idElement}/image")
    ResponseEntity<Resource> lireElementGauche(@PathVariable String codeAcces, @PathVariable Long idQuestion,
                                               @PathVariable Long idElement) {
        return fichier(servirImage.executer(codeAcces, idQuestion, idElement, Cote.GAUCHE));
    }

    /** L'image d'un élément de droite, de la même façon. */
    @GetMapping("/api/public/sessions/{codeAcces}/questions/{idQuestion}/elements-droite/{idElement}/image")
    ResponseEntity<Resource> lireElementDroite(@PathVariable String codeAcces, @PathVariable Long idQuestion,
                                               @PathVariable Long idElement) {
        return fichier(servirImage.executer(codeAcces, idQuestion, idElement, Cote.DROITE));
    }

    /** L'image d'une proposition de QCM (ticket 145), avec les mêmes règles. */
    @GetMapping("/api/public/sessions/{codeAcces}/questions/{idQuestion}/propositions/{idProposition}/image")
    ResponseEntity<Resource> lireProposition(@PathVariable String codeAcces, @PathVariable Long idQuestion,
                                             @PathVariable Long idProposition) {
        return fichier(servirImage.executer(codeAcces, idQuestion, idProposition));
    }

    private static ResponseEntity<Resource> fichier(ImageAServirEtudiant image) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.typeMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate())
                .body(new FileSystemResource(image.fichier()));
    }
}

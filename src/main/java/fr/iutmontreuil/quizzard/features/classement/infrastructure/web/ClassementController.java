package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.net.URI;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.classement.application.ConsulterClassementUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.CreerClassementUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.ListerClassementsUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.ListerQuizClassablesUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.ModifierClassementUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.SupprimerClassementUseCase;
import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.dto.EnregistrerClassementDto;
import jakarta.validation.Valid;

/**
 * UC10 « Créer un classement et le relier à des quiz » (écran E4). Réservé à l'enseignant connecté, lu dans la
 * session, jamais dans la requête. Les réponses qui contiennent des pseudonymes ne sont jamais mises en cache.
 */
@RestController
@RequestMapping("/api/classements")
class ClassementController {

    private final ListerClassementsUseCase listerClassements;
    private final ListerQuizClassablesUseCase listerQuiz;
    private final CreerClassementUseCase creerClassement;
    private final ConsulterClassementUseCase consulterClassement;
    private final ModifierClassementUseCase modifierClassement;
    private final SupprimerClassementUseCase supprimerClassement;

    ClassementController(ListerClassementsUseCase listerClassements, ListerQuizClassablesUseCase listerQuiz,
                         CreerClassementUseCase creerClassement, ConsulterClassementUseCase consulterClassement,
                         ModifierClassementUseCase modifierClassement,
                         SupprimerClassementUseCase supprimerClassement) {
        this.listerClassements = listerClassements;
        this.listerQuiz = listerQuiz;
        this.creerClassement = creerClassement;
        this.consulterClassement = consulterClassement;
        this.modifierClassement = modifierClassement;
        this.supprimerClassement = supprimerClassement;
    }

    @GetMapping
    List<ClassementResumeResponse> lister() {
        return listerClassements.executer().stream().map(ClassementResumeResponse::de).toList();
    }

    @GetMapping("/quiz")
    List<CoursClassableResponse> listerQuiz() {
        return listerQuiz.executer().stream().map(CoursClassableResponse::de).toList();
    }

    @PostMapping
    ResponseEntity<ClassementResponse> creer(@Valid @RequestBody EnregistrerClassementRequete requete) {
        ClassementDetaille cree = creerClassement.executer(dto(requete));
        return ResponseEntity.created(URI.create("/api/classements/" + cree.idClassement()))
                .cacheControl(CacheControl.noStore())
                .body(ClassementResponse.de(cree));
    }

    @GetMapping("/{idClassement}")
    ResponseEntity<ClassementResponse> consulter(@PathVariable Long idClassement) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ClassementResponse.de(consulterClassement.executer(idClassement)));
    }

    @PutMapping("/{idClassement}")
    ResponseEntity<ClassementResponse> modifier(@PathVariable Long idClassement,
                                                @Valid @RequestBody EnregistrerClassementRequete requete) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ClassementResponse.de(modifierClassement.executer(idClassement, dto(requete))));
    }

    @DeleteMapping("/{idClassement}")
    ResponseEntity<Void> supprimer(@PathVariable Long idClassement) {
        supprimerClassement.executer(idClassement);
        return ResponseEntity.noContent().build();
    }

    private static EnregistrerClassementDto dto(EnregistrerClassementRequete requete) {
        return new EnregistrerClassementDto(requete.nom(), requete.idQuiz());
    }
}

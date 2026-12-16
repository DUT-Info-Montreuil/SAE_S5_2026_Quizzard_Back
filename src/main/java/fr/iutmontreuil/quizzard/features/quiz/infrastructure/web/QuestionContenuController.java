package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.quiz.application.DefinirContenuQuestionUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.LireContenuQuestionUseCase;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuDefini;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DefinirContenuDto;
import fr.iutmontreuil.quizzard.features.quiz.domain.MotifSaisi;
import fr.iutmontreuil.quizzard.features.quiz.domain.PaireSaisie;
import fr.iutmontreuil.quizzard.features.quiz.domain.PropositionSaisie;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import jakarta.validation.Valid;

/**
 * UC4 « Choisir le type de question » (écran E3, éléments 5, 6, 7, 13 et 18, bouton « Enregistrer ») : lire le
 * contenu actuel pour remplir l'éditeur, puis l'enregistrer en une requête. Réservé à l'enseignant connecté,
 * propriétaire du cours de la question ; l'enseignant est lu dans la session, jamais dans la requête. La réponse
 * contient les bonnes réponses : jamais en cache.
 */
@RestController
class QuestionContenuController {

    private final LireContenuQuestionUseCase lireContenu;
    private final DefinirContenuQuestionUseCase definirContenu;
    private final EnseignantConnecte enseignantConnecte;

    QuestionContenuController(LireContenuQuestionUseCase lireContenu, DefinirContenuQuestionUseCase definirContenu,
                              EnseignantConnecte enseignantConnecte) {
        this.lireContenu = lireContenu;
        this.definirContenu = definirContenu;
        this.enseignantConnecte = enseignantConnecte;
    }

    @GetMapping("/api/questions/{idQuestion}/contenu")
    ResponseEntity<ContenuQuestionResponse> lire(@PathVariable Long idQuestion) {
        ContenuDefini resultat = lireContenu.executer(idQuestion, enseignantConnecte.idEnseignant());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ContenuQuestionMapper.versReponse(resultat));
    }

    @PutMapping("/api/questions/{idQuestion}/contenu")
    ResponseEntity<ContenuQuestionResponse> definir(@PathVariable Long idQuestion,
                                                    @Valid @RequestBody DefinirContenuRequete requete) {
        ContenuDefini resultat = definirContenu.executer(new DefinirContenuDto(idQuestion,
                enseignantConnecte.idEnseignant(), requete.type(), requete.enonce(),
                liste(requete.propositions()).stream()
                        .map(p -> new PropositionSaisie(p.libelle(), p.estCorrecte(), p.idImage())).toList(),
                liste(requete.paires()).stream()
                        .map(p -> new PaireSaisie(p.elementGauche(), p.elementDroit(), p.idImageGauche(),
                                p.idImageDroite())).toList(),
                liste(requete.motifs()).stream()
                        .map(m -> new MotifSaisi(m.motif(), m.modeMotif())).toList(),
                requete.idImage()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ContenuQuestionMapper.versReponse(resultat));
    }

    private static <T> List<T> liste(List<T> liste) {
        return liste == null ? List.of() : liste;
    }
}

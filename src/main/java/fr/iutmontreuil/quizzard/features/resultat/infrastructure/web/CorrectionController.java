package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.resultat.application.CorrigerReponsesLibresUseCase;
import fr.iutmontreuil.quizzard.features.resultat.application.LireReponsesLibresUseCase;
import fr.iutmontreuil.quizzard.features.resultat.application.TesterMotifUseCase;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrectionEnregistree;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrigerReponsesDto;
import fr.iutmontreuil.quizzard.features.resultat.domain.DecisionGroupe;
import fr.iutmontreuil.quizzard.features.seance.domain.Motif;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import jakarta.validation.Valid;

/**
 * UC16 « Corriger les réponses libres » (écran E11, ouvert depuis les résultats de la séance). Réservé à
 * l'enseignant propriétaire de la séance, lu dans la session de connexion, jamais dans la requête. La lecture des
 * groupes et le test d'un motif n'écrivent rien ; seul « Enregistrer et recalculer » écrit, en une requête. Les
 * réponses contiennent des textes d'étudiants et des pseudonymes : jamais en cache.
 */
@RestController
class CorrectionController {

    private final LireReponsesLibresUseCase lireReponses;
    private final TesterMotifUseCase testerMotif;
    private final CorrigerReponsesLibresUseCase corrigerReponses;
    private final EnseignantConnecte enseignantConnecte;

    CorrectionController(LireReponsesLibresUseCase lireReponses, TesterMotifUseCase testerMotif,
                         CorrigerReponsesLibresUseCase corrigerReponses, EnseignantConnecte enseignantConnecte) {
        this.lireReponses = lireReponses;
        this.testerMotif = testerMotif;
        this.corrigerReponses = corrigerReponses;
        this.enseignantConnecte = enseignantConnecte;
    }

    @GetMapping("/api/sessions/{idSession}/questions/{idQuestion}/reponses-libres")
    ResponseEntity<ReponsesLibresResponse> lire(@PathVariable Long idSession, @PathVariable Long idQuestion) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(CorrectionMapper.versReponse(lireReponses.executer(idSession, idQuestion,
                        enseignantConnecte.idEnseignant())));
    }

    @PostMapping("/api/sessions/{idSession}/questions/{idQuestion}/motifs/test")
    ResponseEntity<MotifTesteResponse> tester(@PathVariable Long idSession, @PathVariable Long idQuestion,
                                              @Valid @RequestBody TesterMotifRequete requete) {
        List<String> acceptes = testerMotif.executer(idSession, idQuestion, enseignantConnecte.idEnseignant(),
                new Motif(requete.motif(), requete.mode()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new MotifTesteResponse(acceptes));
    }

    @PutMapping("/api/sessions/{idSession}/questions/{idQuestion}/corrections")
    ResponseEntity<CorrectionResponse> corriger(@PathVariable Long idSession, @PathVariable Long idQuestion,
                                                @Valid @RequestBody CorrigerReponsesRequete requete) {
        List<DecisionGroupe> decisions = requete.decisions().stream()
                .map(d -> new DecisionGroupe(d.texteNormalise(), d.decision()))
                .toList();
        CorrectionEnregistree resultat = corrigerReponses.executer(new CorrigerReponsesDto(idSession, idQuestion,
                enseignantConnecte.idEnseignant(), decisions));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(CorrectionMapper.versReponse(idSession, idQuestion, resultat));
    }
}

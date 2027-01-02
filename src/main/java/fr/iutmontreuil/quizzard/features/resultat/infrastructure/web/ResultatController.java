package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import fr.iutmontreuil.quizzard.features.resultat.application.ConsulterResultatsSeanceUseCase;
import fr.iutmontreuil.quizzard.features.resultat.application.ExporterResultatsUseCase;
import fr.iutmontreuil.quizzard.features.resultat.application.ListerSeancesDuCoursUseCase;
import fr.iutmontreuil.quizzard.features.resultat.domain.ExportCsv;

/**
 * UC17 « Consulter les résultats d'une séance » (écran E10, ouvert par le bouton « Résultats » d'un cours sur E2) et
 * UC18 « Exporter les résultats en CSV » (bouton « Exporter en CSV » de E10). Routes réservées à l'enseignant
 * propriétaire, lu dans la session de connexion par les cas d'usage. Les deux lectures de l'UC17 n'écrivent rien ;
 * l'export est une action sensible journalisée. Les résultats contiennent des pseudonymes et, pour un quiz noté, des
 * identités : jamais en cache.
 */
@RestController
class ResultatController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ListerSeancesDuCoursUseCase listerSeances;
    private final ConsulterResultatsSeanceUseCase consulterResultats;
    private final ExporterResultatsUseCase exporterResultats;
    private final Clock horloge;

    ResultatController(ListerSeancesDuCoursUseCase listerSeances, ConsulterResultatsSeanceUseCase consulterResultats,
                       ExporterResultatsUseCase exporterResultats, Clock horloge) {
        this.listerSeances = listerSeances;
        this.consulterResultats = consulterResultats;
        this.exporterResultats = exporterResultats;
        this.horloge = horloge;
    }

    @GetMapping("/api/cours/{idCours}/sessions")
    ResponseEntity<List<SeanceResumeeResponse>> listerSeances(@PathVariable Long idCours) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(listerSeances.executer(idCours).stream()
                        .map(s -> SeanceResumeeResponse.de(s, horloge.getZone()))
                        .toList());
    }

    @GetMapping("/api/sessions/{idSession}/resultats")
    ResponseEntity<ResultatsSeanceResponse> consulter(@PathVariable Long idSession) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ResultatsSeanceResponse.de(consulterResultats.executer(idSession), horloge.getZone()));
    }

    /** UC18 : le fichier en pièce jointe. Une erreur garde le corps JSON commun ({@code GestionnaireErreurs}). */
    @GetMapping("/api/sessions/{idSession}/export.csv")
    ResponseEntity<byte[]> exporter(@PathVariable Long idSession) {
        ExportCsv export = exporterResultats.executer(idSession);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(export.nomFichier()).build().toString())
                .body(export.octets());
    }
}

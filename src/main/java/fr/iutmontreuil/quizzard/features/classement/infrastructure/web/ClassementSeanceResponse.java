package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneClassement;

/**
 * Classement projeté (E6) : réponse de {@code GET /api/sessions/{idSession}/classement} et corps du message
 * {@code /topic/sessions/{codeAcces}/classement} (UC12), pour que les deux restent identiques.
 * Pseudonymes et scores seulement, jamais une identité.
 */
public record ClassementSeanceResponse(String titre, int position, boolean cumule, int nombreParticipants,
                                       List<Ligne> lignes) {

    public record Ligne(int rang, String pseudonyme, int scoreTotal, int evolution) {

        static Ligne de(LigneClassement l) {
            return new Ligne(l.rang(), l.pseudonyme(), l.scoreTotal(), l.evolution());
        }
    }

    public static ClassementSeanceResponse de(ClassementProjete c) {
        return new ClassementSeanceResponse(c.titre(), c.position(), c.cumule(), c.nombreParticipants(),
                c.lignes().stream().map(Ligne::de).toList());
    }
}

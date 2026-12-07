package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneClassement;

/**
 * Classement projeté (E6) : même contenu que le futur message {@code /topic/sessions/{codeAcces}/classement}.
 * Pseudonymes et scores seulement, jamais une identité.
 */
record ClassementSeanceResponse(String titre, int position, boolean cumule, int nombreParticipants,
                                List<Ligne> lignes) {

    record Ligne(int rang, String pseudonyme, int scoreTotal, int evolution) {

        static Ligne de(LigneClassement l) {
            return new Ligne(l.rang(), l.pseudonyme(), l.scoreTotal(), l.evolution());
        }
    }

    static ClassementSeanceResponse de(ClassementProjete c) {
        return new ClassementSeanceResponse(c.titre(), c.position(), c.cumule(), c.nombreParticipants(),
                c.lignes().stream().map(Ligne::de).toList());
    }
}

package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceResumee;

/** Séance terminée dans l'historique d'un cours (UC17, E10 élément 1). */
record SeanceResumeeResponse(Long idSession, OffsetDateTime dateCloture, Long idQuiz, String titreQuiz,
                             boolean estNote, int nbParticipants) {

    static SeanceResumeeResponse de(SeanceResumee s, ZoneId fuseau) {
        return new SeanceResumeeResponse(s.idSession(), ResultatsSeanceResponse.avecDecalage(s.dateCloture(), fuseau),
                s.idQuiz(), s.titreQuiz(), s.estNote(), s.nbParticipants());
    }
}

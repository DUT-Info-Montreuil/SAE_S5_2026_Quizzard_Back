package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import fr.iutmontreuil.quizzard.features.classement.domain.RangParticipant;

/**
 * Réponse de {@code GET /api/public/sessions/{codeAcces}/classement/moi} (écran E9) : la seule ligne de l'étudiant,
 * sans pseudonyme ni score des autres.
 *
 * @param position rang de la dernière question close dans la séance, 0 si aucune n'est close
 * @param rang     rang de l'étudiant, {@code null} avant la clôture de la première question
 */
record MonRangResponse(int position, Integer rang, int nombreParticipants, int evolution, int points,
                       int scoreTotal) {

    static MonRangResponse de(RangParticipant r) {
        return new MonRangResponse(r.position(), r.rang(), r.nombreParticipants(), r.evolution(), r.points(),
                r.scoreTotal());
    }
}

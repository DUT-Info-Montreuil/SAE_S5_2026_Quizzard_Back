package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.Objects;
import java.util.Set;

import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;

/**
 * Réponse d'un participant à une question de la séance, lue pour ses résultats (UC17).
 *
 * @param pointsFinaux        points après correction éventuelle (UC16)
 * @param tempsReponseMs      temps mesuré par le serveur
 * @param propositionsCochees propositions cochées d'un QCM, vide pour les autres types
 * @param nbPairesJustes      liens justes d'une question « points à relier », 0 pour les autres types
 */
public record ReponseSeance(Long idParticipant, Long idQuestion, int pointsFinaux, long tempsReponseMs,
                            StatutCorrection statut, Set<Long> propositionsCochees, int nbPairesJustes) {

    public ReponseSeance {
        Objects.requireNonNull(idParticipant);
        Objects.requireNonNull(idQuestion);
        Objects.requireNonNull(statut);
        propositionsCochees = Set.copyOf(propositionsCochees);
    }
}

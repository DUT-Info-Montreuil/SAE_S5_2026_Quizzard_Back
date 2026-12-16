package fr.iutmontreuil.quizzard.features.seance.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Écran à projeter après la clôture d'une question, selon la configuration du quiz (UC14).
 *
 * @param rang                 ordre d'affichage parmi les écrans de la question
 * @param delaiApresClotureSec secondes entre la clôture de la question et l'affichage
 * @param parametres           réglages propres au type, réglés par l'enseignant (UC14) : {@code nbLignes} pour le
 *                             classement, {@code afficherPourcentages} pour la répartition ; jamais {@code null}
 */
public record EcranIntermediaire(TypeEcran type, int rang, int delaiApresClotureSec, Map<String, Object> parametres) {

    public EcranIntermediaire {
        parametres = parametres == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(parametres));
    }

    /** Écran sans paramètre. */
    public EcranIntermediaire(TypeEcran type, int rang, int delaiApresClotureSec) {
        this(type, rang, delaiApresClotureSec, Map.of());
    }
}

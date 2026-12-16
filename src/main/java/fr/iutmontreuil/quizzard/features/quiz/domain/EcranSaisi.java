package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Map;

/**
 * Écran intermédiaire tel que l'enseignant l'a saisi (UC14), avant tout contrôle : {@link SequenceEcrans#de} le
 * vérifie et le transforme en {@link EcranIntermediaire}. Le type reste un texte pour qu'un type inconnu soit une
 * règle métier (422) et non une requête mal formée.
 *
 * @param parametres réglages propres au type, ou {@code null} pour les valeurs par défaut
 */
public record EcranSaisi(String typeEcran, Integer rang, Integer delaiApresClotureSec, Map<String, Object> parametres) {
}

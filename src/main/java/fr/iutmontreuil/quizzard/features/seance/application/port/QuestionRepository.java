package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.seance.domain.Question;

/**
 * Lecture d'une question jouée dans une séance, avec son contenu attendu (propositions, paires, motifs), et le
 * barème et la durée effective figés au lancement de la séance (table {@code seance_question}, V4) : jamais le
 * barème actuel de la question, que l'enseignant peut avoir modifié depuis (UC13).
 */
public interface QuestionRepository {

    /** Vide si la question n'a pas été figée pour cette séance (elle n'en fait pas partie). */
    Optional<Question> trouverPourSeance(Long idSession, Long idQuestion);
}

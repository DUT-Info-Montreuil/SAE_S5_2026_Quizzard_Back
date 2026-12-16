package fr.iutmontreuil.quizzard.features.resultat.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionACorriger;

/** Question jouée dans une séance, avec le barème et la durée figés à son lancement ({@code seance_question}). */
public interface QuestionACorrigerRepository {

    /** Vide si la question n'a pas été jouée dans cette séance (hors du quiz, ou inexistante). */
    Optional<QuestionACorriger> trouver(Long idSession, Long idQuestion);
}

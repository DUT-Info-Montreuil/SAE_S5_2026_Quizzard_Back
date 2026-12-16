package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.util.List;
import java.util.Optional;

import fr.iutmontreuil.quizzard.features.classement.domain.ScoreAClasser;
import fr.iutmontreuil.quizzard.features.classement.domain.SeanceAClasser;

/** Lecture d'une séance et des scores de ses participants pour le classement projeté (aucune écriture). */
public interface ClassementSeanceRepository {

    /** Séance avec son enseignant, le titre de son quiz et ses questions dans l'ordre ; vide si elle n'existe pas. */
    Optional<SeanceAClasser> trouver(Long idSession);

    /**
     * Scores des participants de la séance.
     *
     * @param idQuestionOuverte         question encore ouverte, ou {@code null}
     * @param idQuestionDerniereCloture dernière question close, ou {@code null}
     */
    List<ScoreAClasser> scores(Long idSession, Long idQuestionOuverte, Long idQuestionDerniereCloture);
}

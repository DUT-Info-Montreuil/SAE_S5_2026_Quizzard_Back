package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Décision de l'enseignant sur un groupe de réponses libres d'une séance (table {@code correction}), datée et
 * attribuée : preuve de la note. Une seule par séance, question et texte normalisé ; une nouvelle décision remplace
 * l'ancienne.
 *
 * @param idCorrection identifiant, {@code null} avant l'enregistrement
 */
public record Correction(Long idCorrection, Long idSession, Long idQuestion, String texteNormalise,
                         Decision decision, LocalDateTime dateDecision, Long idEnseignant) {

    public Correction {
        Objects.requireNonNull(idSession);
        Objects.requireNonNull(idQuestion);
        Objects.requireNonNull(texteNormalise);
        Objects.requireNonNull(decision);
        Objects.requireNonNull(dateDecision);
        Objects.requireNonNull(idEnseignant);
    }

    public Correction avecId(Long id) {
        return new Correction(id, idSession, idQuestion, texteNormalise, decision, dateDecision, idEnseignant);
    }

    /** Sans le texte, qui est une réponse d'étudiant. */
    @Override
    public String toString() {
        return "Correction[idCorrection=" + idCorrection + ", idSession=" + idSession + ", idQuestion=" + idQuestion
                + ", decision=" + decision + "]";
    }
}

package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.List;
import java.util.Objects;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.Motif;

/**
 * Question jouée dans une séance, vue par la correction (UC16) : son type, son énoncé et ses motifs pour l'écran,
 * et le barème et la durée effective <strong>figés au lancement de la séance</strong> ({@code seance_question}), qui
 * servent à recalculer les points.
 *
 * @param dureeSec durée effective de la question pendant la séance, en secondes
 */
public record QuestionACorriger(Long idQuestion, TypeQuestion type, String enonce, Bareme bareme, int dureeSec,
                                List<Motif> motifs) {

    public QuestionACorriger {
        Objects.requireNonNull(idQuestion);
        Objects.requireNonNull(type);
        Objects.requireNonNull(bareme);
        if (dureeSec <= 0) {
            throw new IllegalArgumentException("dureeSec doit être positive : " + dureeSec);
        }
        motifs = List.copyOf(motifs);
    }

    /**
     * Seules les réponses libres se corrigent : les autres types sont notés automatiquement.
     *
     * @throws QuestionNonLibreException si la question n'est pas à réponse libre (422)
     */
    public void verifierLibre() {
        if (type != TypeQuestion.REPONSE_LIBRE) {
            throw new QuestionNonLibreException();
        }
    }

    /** Durée T de la formule des points, en millisecondes. */
    public long dureeMs() {
        return dureeSec * 1000L;
    }
}

package fr.iutmontreuil.quizzard.features.classement.domain;

import java.util.List;
import java.util.Objects;

import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;

/**
 * Séance dont l'enseignant projette le classement (E6). Les questions n'ont pas d'ordre propre : il vient des pages
 * de quiz de la version projetée (même règle que la séance), d'où la liste {@code questions} dans l'ordre.
 *
 * @param positionCourante position de la question courante (0 avant la première, 1 pour la première)
 * @param questionOuverte  vrai si la question courante attend encore des réponses : elle ne compte pas encore
 * @param questions        identifiants des questions de la séance, dans l'ordre de passage
 */
public record SeanceAClasser(Long idSession, Long idEnseignant, String titreQuiz, int positionCourante,
                             boolean questionOuverte, List<Long> questions) {

    public SeanceAClasser {
        questions = List.copyOf(questions);
    }

    /** @throws AccesSeanceRefuseException si la séance appartient à un autre enseignant (403) */
    public void verifierProprietaire(Long idEnseignantConnecte) {
        if (!Objects.equals(idEnseignant, idEnseignantConnecte)) {
            throw new AccesSeanceRefuseException();
        }
    }

    /** Position de la dernière question close (0 si aucune ne l'est encore). */
    public int positionDerniereCloture() {
        int position = questionOuverte ? positionCourante - 1 : positionCourante;
        return Math.clamp(position, 0, questions.size());
    }

    /** Question encore ouverte, ou {@code null}. */
    public Long idQuestionOuverte() {
        return questionOuverte ? question(positionCourante) : null;
    }

    /** Dernière question close, ou {@code null} avant la première clôture. */
    public Long idQuestionDerniereCloture() {
        return question(positionDerniereCloture());
    }

    private Long question(int position) {
        return position >= 1 && position <= questions.size() ? questions.get(position - 1) : null;
    }
}

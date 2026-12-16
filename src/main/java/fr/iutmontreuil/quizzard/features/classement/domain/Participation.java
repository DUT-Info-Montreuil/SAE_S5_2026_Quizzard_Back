package fr.iutmontreuil.quizzard.features.classement.domain;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

/**
 * Participation d'un étudiant à une séance close d'un quiz relié : la matière première du classement cumulé.
 * <p>
 * Un même étudiant se reconnaît d'une séance à l'autre par son identifiant LDAP en quiz noté, par son pseudonyme
 * (au mieux, sans tenir compte des majuscules ni des espaces autour) en quiz non noté (DESIGN.md §7). Ces valeurs
 * sont des données personnelles : elles ne sortent jamais du back-end et {@link #toString()} les masque.
 *
 * @param identifiantLdap identifiant de l'annuaire en quiz noté, {@code null} sinon
 * @param score           score total du participant dans la séance ({@code participant.score_total})
 * @param tempsMs         somme des temps de ses réponses dans la séance
 * @param dateEntree      entrée dans la séance (départage et choix du pseudonyme affiché)
 */
public record Participation(Long idQuiz, Long idSession, String identifiantLdap, String pseudonyme, int score,
                            long tempsMs, LocalDateTime dateEntree) {

    public Participation {
        Objects.requireNonNull(idQuiz);
        Objects.requireNonNull(pseudonyme);
        Objects.requireNonNull(dateEntree);
    }

    /** Clé qui reconnaît la même personne d'une séance à l'autre ; interne, jamais envoyée au client. */
    public String clePersonne() {
        if (identifiantLdap != null && !identifiantLdap.isBlank()) {
            return "L:" + identifiantLdap.strip().toLowerCase(Locale.ROOT);
        }
        return "P:" + pseudonyme.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return "Participation[idQuiz=" + idQuiz + ", idSession=" + idSession + ", score=" + score + "]";
    }
}

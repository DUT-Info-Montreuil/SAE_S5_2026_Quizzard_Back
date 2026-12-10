package fr.iutmontreuil.quizzard.features.seance.domain;

import java.text.Collator;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Rangs des participants après la clôture d'une question (DESIGN.md §7, règle du client du 09/12/2026) : score
 * décroissant ; les ex aequo partagent le même rang et le rang suivant est sauté (1, 2, 2, 4). À l'affichage, les ex
 * aequo se suivent dans l'ordre alphabétique de leur pseudonyme ({@link #ORDRE_DES_PSEUDONYMES}). Ni le temps de
 * réponse ni l'ordre d'arrivée ne comptent. Seule règle du projet : message de l'étudiant (UC7), classement projeté
 * et rang de l'étudiant (UC11, UC12), résultats (UC17).
 */
public final class ClassementDeSeance {

    private ClassementDeSeance() {
    }

    /**
     * @param rang      1 pour le premier
     * @param evolution places gagnées (positif) ou perdues (négatif) depuis la question précédente
     */
    public record Rang(int rang, int evolution) {
    }

    /** Position d'un participant dans un classement, avant ou après la question. */
    private record Ligne(Long idParticipant, int score, String pseudonyme) {
    }

    /**
     * Ordre d'affichage des ex aequo : alphabétique français, accents rangés à leur lettre ({@code Élodie} après
     * {@code Eddy}), majuscules et minuscules confondues. {@code compare} du {@link Collator} est synchronisé : le
     * comparateur peut être partagé.
     */
    public static final Comparator<String> ORDRE_DES_PSEUDONYMES = Comparator.nullsLast(alphabetique()::compare);

    private static final Comparator<Ligne> ORDRE = Comparator.comparingInt(Ligne::score).reversed()
            .thenComparing(Ligne::pseudonyme, ORDRE_DES_PSEUDONYMES)
            .thenComparing(Ligne::idParticipant);

    private static Collator alphabetique() {
        Collator collator = Collator.getInstance(Locale.FRENCH);
        collator.setStrength(Collator.SECONDARY);
        return collator;
    }

    /**
     * Rang de chaque participant, par identifiant.
     *
     * @param premiereQuestion vrai pour la première question : il n'y a pas de classement précédent, l'évolution vaut 0
     */
    public static Map<Long, Rang> apresQuestion(List<ScoreParticipant> scores, boolean premiereQuestion) {
        Map<Long, Integer> apres = rangs(scores, s -> new Ligne(s.idParticipant(), s.scoreTotal(), s.pseudonyme()));
        Map<Long, Integer> avant = premiereQuestion ? apres : rangs(scores,
                s -> new Ligne(s.idParticipant(), s.scoreTotal() - s.pointsQuestion(), s.pseudonyme()));
        Map<Long, Rang> resultat = new HashMap<>();
        apres.forEach((id, rang) -> resultat.put(id, new Rang(rang, avant.get(id) - rang)));
        return resultat;
    }

    /**
     * Rang de chaque participant à la dernière clôture, pour l'afficher en permanence à l'étudiant (QUIZZARD-84).
     * Pendant une question ouverte, ses points n'y entrent pas : ils diraient si la réponse
     * est juste avant la clôture (même ordre que {@link #apresQuestion}).
     *
     * @param scores          scores avec ce que la question courante a rapporté
     * @param questionOuverte vrai si la question courante attend encore des réponses
     */
    public static Map<Long, Integer> rangsALaDerniereCloture(List<ScoreParticipant> scores, boolean questionOuverte) {
        return rangs(scores, s -> new Ligne(s.idParticipant(), scoreALaDerniereCloture(s, questionOuverte),
                s.pseudonyme()));
    }

    /** Score à la dernière clôture : sans les points de la question encore ouverte. */
    public static int scoreALaDerniereCloture(ScoreParticipant score, boolean questionOuverte) {
        return questionOuverte ? score.scoreTotal() - score.pointsQuestion() : score.scoreTotal();
    }

    private static Map<Long, Integer> rangs(List<ScoreParticipant> scores, Function<ScoreParticipant, Ligne> ligne) {
        List<Ligne> tri = scores.stream().map(ligne).sorted(ORDRE).toList();
        Map<Long, Integer> rangs = new HashMap<>();
        int rang = 0;
        Integer scorePrecedent = null;
        for (int i = 0; i < tri.size(); i++) {
            Ligne l = tri.get(i);
            // Les ex aequo gardent le même rang ; un nouveau score prend sa place dans la liste, ce qui saute autant
            // de rangs qu'il y avait d'ex aequo avant lui (1, 2, 2, 4).
            if (scorePrecedent == null || l.score() != scorePrecedent) {
                rang = i + 1;
                scorePrecedent = l.score();
            }
            rangs.put(l.idParticipant(), rang);
        }
        return rangs;
    }
}

package fr.iutmontreuil.quizzard.features.classement.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lignes d'un classement enregistré (UC10, écran E4), calculées à la lecture, jamais stockées.
 * <p>
 * Pour chaque quiz relié, toutes les séances closes comptent ; une séance préparée ou en cours ne compte pas encore.
 * Les scores d'une même personne ({@link Participation#clePersonne()}) sont additionnés. Ordre : score décroissant,
 * puis temps de réponse cumulé le plus faible, puis première entrée la plus ancienne (même règle que le classement
 * de séance, DESIGN.md §7), puis pseudonyme pour un ordre stable. Les rangs se suivent sans ex æquo.
 *
 * @param nombreParticipants personnes distinctes classées
 * @param lignes             triées par rang ; vide si aucune séance close
 */
public record ClassementCumule(int nombreParticipants, List<LigneCumulee> lignes) {

    public ClassementCumule {
        lignes = List.copyOf(lignes);
    }

    public static ClassementCumule calculer(Collection<Participation> participations) {
        Map<String, Cumul> parPersonne = new LinkedHashMap<>();
        for (Participation p : participations) {
            parPersonne.computeIfAbsent(p.clePersonne(), _ -> new Cumul()).ajouter(p);
        }
        List<Cumul> tries = new ArrayList<>(parPersonne.values());
        tries.sort(Comparator.comparingLong((Cumul c) -> c.score).reversed()
                .thenComparingLong(c -> c.tempsMs)
                .thenComparing(c -> c.premiereEntree)
                .thenComparing(c -> c.pseudonyme));
        List<LigneCumulee> lignes = new ArrayList<>(tries.size());
        for (int i = 0; i < tries.size(); i++) {
            Cumul c = tries.get(i);
            lignes.add(new LigneCumulee(i + 1, c.pseudonyme, Math.toIntExact(c.score), c.seances));
        }
        return new ClassementCumule(lignes.size(), lignes);
    }

    /** Nombre de personnes distinctes parmi des participations (colonne « participants » d'E4). */
    public static int personnesDistinctes(Collection<Participation> participations) {
        return (int) participations.stream().map(Participation::clePersonne).distinct().count();
    }

    /** Totaux d'une personne pendant le calcul. */
    private static final class Cumul {
        private long score;
        private long tempsMs;
        private int seances;
        private LocalDateTime premiereEntree;
        private LocalDateTime derniereEntree;
        private String pseudonyme;

        void ajouter(Participation p) {
            score += p.score();
            tempsMs += p.tempsMs();
            seances++;
            if (premiereEntree == null || p.dateEntree().isBefore(premiereEntree)) {
                premiereEntree = p.dateEntree();
            }
            if (derniereEntree == null || !p.dateEntree().isBefore(derniereEntree)) {
                derniereEntree = p.dateEntree();
                pseudonyme = p.pseudonyme();
            }
        }
    }
}

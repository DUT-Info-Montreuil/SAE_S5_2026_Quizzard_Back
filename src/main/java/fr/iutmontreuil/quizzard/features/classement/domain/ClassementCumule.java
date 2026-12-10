package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance;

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
 * Les scores d'une même personne ({@link Participation#clePersonne()}) sont additionnés. Même règle que le classement
 * de séance (DESIGN.md §7, règle du client du 09/12/2026) : score décroissant ; les ex aequo partagent le même rang et
 * le rang suivant est sauté (1, 2, 2, 4) ; à l'affichage, les ex aequo se suivent dans l'ordre alphabétique de leur
 * pseudonyme ({@link ClassementDeSeance#ORDRE_DES_PSEUDONYMES}). Ni le temps de réponse ni l'ordre d'arrivée ne
 * comptent.
 *
 * @param nombreParticipants personnes distinctes classées
 * @param lignes             triées par rang ; vide si aucune séance close
 */
public record ClassementCumule(int nombreParticipants, List<LigneCumulee> lignes) {

    /** Score décroissant, puis pseudonyme ; la clé de la personne rend l'ordre stable entre homonymes. */
    private static final Comparator<Cumul> ORDRE = Comparator.comparingLong((Cumul c) -> c.score).reversed()
            .thenComparing(c -> c.pseudonyme, ClassementDeSeance.ORDRE_DES_PSEUDONYMES)
            .thenComparing(c -> c.cle);

    public ClassementCumule {
        lignes = List.copyOf(lignes);
    }

    public static ClassementCumule calculer(Collection<Participation> participations) {
        Map<String, Cumul> parPersonne = new LinkedHashMap<>();
        for (Participation p : participations) {
            parPersonne.computeIfAbsent(p.clePersonne(), Cumul::new).ajouter(p);
        }
        List<Cumul> tries = new ArrayList<>(parPersonne.values());
        tries.sort(ORDRE);
        List<LigneCumulee> lignes = new ArrayList<>(tries.size());
        int rang = 0;
        Long scorePrecedent = null;
        for (int i = 0; i < tries.size(); i++) {
            Cumul c = tries.get(i);
            // Les ex aequo gardent le même rang ; un nouveau score prend sa place dans la liste, ce qui saute autant
            // de rangs qu'il y avait d'ex aequo avant lui (1, 2, 2, 4), comme ClassementDeSeance.
            if (scorePrecedent == null || c.score != scorePrecedent) {
                rang = i + 1;
                scorePrecedent = c.score;
            }
            lignes.add(new LigneCumulee(rang, c.pseudonyme, Math.toIntExact(c.score), c.seances));
        }
        return new ClassementCumule(lignes.size(), lignes);
    }

    /** Nombre de personnes distinctes parmi des participations (colonne « participants » d'E4). */
    public static int personnesDistinctes(Collection<Participation> participations) {
        return (int) participations.stream().map(Participation::clePersonne).distinct().count();
    }

    /** Totaux d'une personne pendant le calcul. */
    private static final class Cumul {
        private final String cle;
        private long score;
        private int seances;
        private LocalDateTime derniereEntree;
        private String pseudonyme;

        Cumul(String cle) {
            this.cle = cle;
        }

        void ajouter(Participation p) {
            score += p.score();
            seances++;
            if (derniereEntree == null || !p.dateEntree().isBefore(derniereEntree)) {
                derniereEntree = p.dateEntree();
                pseudonyme = p.pseudonyme();
            }
        }
    }
}

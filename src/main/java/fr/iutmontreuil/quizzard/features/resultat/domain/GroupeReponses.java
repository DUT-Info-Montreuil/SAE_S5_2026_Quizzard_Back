package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;

/**
 * Réponses libres identiques une fois normalisées (DESIGN.md §5) : l'enseignant les tranche d'un seul geste (UC16).
 * 300 réponses se réduisent ainsi à quelques dizaines de groupes.
 *
 * @see fr.iutmontreuil.quizzard.features.seance.domain.TexteReponse#normaliser(String)
 */
public class GroupeReponses {

    private final String texteNormalise;
    private final String exemple;
    private final List<ReponseACorriger> reponses;

    /**
     * @param exemple un texte tel que saisi par un étudiant, pour l'affichage
     * @param reponses au moins une réponse, toutes de ce texte normalisé
     */
    public GroupeReponses(String texteNormalise, String exemple, List<ReponseACorriger> reponses) {
        this.texteNormalise = Objects.requireNonNull(texteNormalise);
        this.exemple = Objects.requireNonNull(exemple);
        if (reponses.isEmpty()) {
            throw new IllegalArgumentException("Un groupe compte au moins une réponse.");
        }
        this.reponses = List.copyOf(reponses);
    }

    /**
     * Applique la décision à toutes les réponses du groupe : VALIDEE donne les points d'une réponse juste, avec le
     * barème figé et le temps de réponse enregistré ({@code calculerPoints(t, T, 1)}) ; REFUSEE donne 0 point.
     *
     * @return les réponses dont le statut ou les points finaux ont changé
     */
    public List<ReponseACorriger> trancher(Decision decision, Bareme bareme, long dureeMs) {
        List<ReponseACorriger> modifiees = new ArrayList<>();
        for (ReponseACorriger reponse : reponses) {
            int points = decision == Decision.VALIDEE
                    ? bareme.calculerPoints(reponse.tempsReponseMs(), dureeMs, 1)
                    : 0;
            if (reponse.appliquer(decision, points)) {
                modifiees.add(reponse);
            }
        }
        return modifiees;
    }

    /** A_EXAMINER s'il reste une réponse à examiner, sinon le statut commun des réponses. */
    public StatutCorrection statut() {
        return nbAExaminer() > 0 ? StatutCorrection.A_EXAMINER : reponses.getFirst().statut();
    }

    /** Décision déjà enregistrée pour ce groupe, ou {@code null} s'il n'a pas encore été tranché. */
    public Decision decision() {
        return switch (statut()) {
            case VALIDEE -> Decision.VALIDEE;
            case REFUSEE -> Decision.REFUSEE;
            default -> null;
        };
    }

    public int nbAExaminer() {
        return (int) reponses.stream().filter(r -> r.statut() == StatutCorrection.A_EXAMINER).count();
    }

    public int nbReponses() {
        return reponses.size();
    }

    public String texteNormalise() {
        return texteNormalise;
    }

    public String exemple() {
        return exemple;
    }

    public List<ReponseACorriger> reponses() {
        return reponses;
    }

    /** Sans le texte, qui est une réponse d'étudiant. */
    @Override
    public String toString() {
        return "GroupeReponses[nbReponses=" + reponses.size() + ", statut=" + statut() + "]";
    }
}

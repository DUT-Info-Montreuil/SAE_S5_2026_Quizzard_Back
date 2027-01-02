package fr.iutmontreuil.quizzard.features.cours.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Recherche de la position de chaque page insérée dans une nouvelle version du PDF (UC6) : la page qui la précédait est
 * reconnue à son texte. Ce n'est qu'une proposition, que l'enseignant valide.
 */
public final class ReapplicationQuiz {

    /** Part des mots du repère à retrouver dans une page pour la reconnaître (à confirmer par un prototype). */
    static final double SEUIL_RESSEMBLANCE = 0.8;
    /** Nombre de mots distincts en dessous duquel un repère ne permet pas de reconnaître une page. */
    static final int NB_MOTS_MIN = 5;

    private ReapplicationQuiz() {
    }

    private record Emplacement(int numeroPage, EtatProposition etat) {
    }

    /**
     * @param pages         pages de la version précédente, dans l'ordre d'affichage
     * @param textesAncien  un texte par page du PDF précédent ; vide s'il n'a pas pu être lu
     * @param textesNouveau un texte par page du nouveau PDF ; vide s'il n'a pas pu être lu
     * @param nbPages       nombre de pages du nouveau PDF
     * @return une proposition par page reçue, dans l'ordre d'affichage, rangs consécutifs à partir de 0
     */
    public static List<PageProposee> proposer(List<PageAReappliquer> pages, List<String> textesAncien,
                                              List<String> textesNouveau, int nbPages) {
        List<PageProposee> proposees = new ArrayList<>();
        Map<Integer, Integer> nbParEndroit = new HashMap<>();
        for (PageAReappliquer page : pages) {
            Emplacement emplacement = chercher(page, textesAncien, textesNouveau, nbPages);
            int numeroPage = emplacement.numeroPage();
            // Les pages arrivent dans l'ordre d'affichage : celles proposées au même endroit le gardent.
            int ordre = nbParEndroit.merge(numeroPage, 1, Integer::sum) - 1;
            proposees.add(new PageProposee(numeroPage, ordre, page.numeroPage(), repere(numeroPage, textesNouveau),
                    page.aVerifier() ? EtatProposition.A_VERIFIER : emplacement.etat(), page.idQuestion(),
                    page.idClassement()));
        }
        proposees.sort(Comparator.comparingInt(PageProposee::numeroPage).thenComparingInt(PageProposee::ordre));
        return List.copyOf(proposees);
    }

    private static Emplacement chercher(PageAReappliquer page, List<String> textesAncien, List<String> textesNouveau,
                                        int nbPages) {
        int origine = page.numeroPage();
        if (origine == 0) {
            return new Emplacement(0, EtatProposition.INCHANGEE);
        }
        RepereTexte repere = origine > textesAncien.size() ? RepereTexte.enregistre(page.repereTexte())
                : RepereTexte.deLaPage(textesAncien.get(origine - 1));
        List<Integer> retenues = repere.estFiable() ? plusRessemblantes(repere, textesNouveau) : List.of();
        if (retenues.isEmpty()) {
            return new Emplacement(Math.min(origine, nbPages), EtatProposition.A_VERIFIER);
        }
        if (retenues.contains(origine)) {
            return new Emplacement(origine, EtatProposition.INCHANGEE);
        }
        int plusProche = retenues.stream().min(Comparator.comparingInt(n -> Math.abs(n - origine))).orElseThrow();
        return new Emplacement(plusProche,
                retenues.size() == 1 ? EtatProposition.DEPLACEE : EtatProposition.A_VERIFIER);
    }

    /** Numéros des pages à égalité à la meilleure ressemblance ; vide si aucune n'atteint le seuil. */
    private static List<Integer> plusRessemblantes(RepereTexte repere, List<String> textes) {
        double meilleure = SEUIL_RESSEMBLANCE;
        List<Integer> retenues = new ArrayList<>();
        for (int i = 0; i < textes.size(); i++) {
            double ressemblance = repere.ressemblance(textes.get(i));
            if (ressemblance > meilleure) {
                meilleure = ressemblance;
                retenues.clear();
            }
            if (ressemblance == meilleure) {
                retenues.add(i + 1);
            }
        }
        return retenues;
    }

    /** Repère de la nouvelle page, ou {@code null} si son texte n'a pas pu être lu. */
    private static String repere(int numeroPage, List<String> textes) {
        if (textes.size() < Math.max(numeroPage, 1)) {
            return null;
        }
        return (numeroPage == 0 ? RepereTexte.avantLaPage(textes.getFirst())
                : RepereTexte.deLaPage(textes.get(numeroPage - 1))).texte();
    }
}

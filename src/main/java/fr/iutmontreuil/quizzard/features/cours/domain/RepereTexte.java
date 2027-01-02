package fr.iutmontreuil.quizzard.features.cours.domain;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Repère d'une page insérée (UC6) : la fin du texte de la page du PDF qui la précède. Il sert à retrouver cette page
 * dans une nouvelle version du PDF.
 *
 * @param texte 300 caractères au plus, espaces normalisés, ou {@code null} si la page n'a pas de texte
 * @param mots  mots distincts du repère, en minuscules, sans ceux composés seulement de chiffres : le numéro de
 *              diapositive change d'une version à l'autre
 */
public record RepereTexte(String texte, Set<String> mots) {

    /** Espaces, caractères de contrôle (dont le caractère nul) et demi-codets isolés, que PostgreSQL refuse. */
    private static final Pattern A_NETTOYER = Pattern.compile("[\\s\\p{Cntrl}\\p{Cs}]+");
    private static final Pattern ENTRE_LES_MOTS = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    /** Vide compris : le découpage en laisse un devant un texte qui commence par un séparateur. */
    private static final Pattern NOMBRE = Pattern.compile("\\p{N}*");

    /** Repère d'une page placée après la page qui porte ce texte : ses 300 derniers caractères. */
    public static RepereTexte deLaPage(String textePage) {
        String propre = nettoyer(textePage);
        return enregistre(estCourt(propre) ? propre
                : propre.substring(propre.offsetByCodePoints(propre.length(), -PageQuiz.LONGUEUR_MAX_REPERE)));
    }

    /** Repère d'une page placée avant la première page du PDF : les 300 premiers caractères de celle-ci. */
    static RepereTexte avantLaPage(String textePage) {
        String propre = nettoyer(textePage);
        return enregistre(estCourt(propre) ? propre
                : propre.substring(0, propre.offsetByCodePoints(0, PageQuiz.LONGUEUR_MAX_REPERE)));
    }

    /** Repère déjà calculé, lu en base ; {@code null} s'il n'y en a pas. */
    static RepereTexte enregistre(String repere) {
        String propre = nettoyer(repere);
        return new RepereTexte(propre.isEmpty() ? null : propre, mots(propre));
    }

    /** Faux pour une page scannée, une image seule ou un titre court : trop peu de mots pour reconnaître la page. */
    public boolean estFiable() {
        return mots.size() >= ReapplicationQuiz.NB_MOTS_MIN;
    }

    /** Part des mots distincts du repère présents dans le texte de la page, de 0 (aucun) à 1 (tous). */
    public double ressemblance(String textePage) {
        if (mots.isEmpty()) {
            return 0;
        }
        Set<String> motsDeLaPage = mots(textePage);
        return (double) mots.stream().filter(motsDeLaPage::contains).count() / mots.size();
    }

    private static boolean estCourt(String texte) {
        return texte.codePointCount(0, texte.length()) <= PageQuiz.LONGUEUR_MAX_REPERE;
    }

    private static String nettoyer(String texte) {
        return texte == null ? "" : A_NETTOYER.matcher(texte).replaceAll(" ").strip();
    }

    private static Set<String> mots(String texte) {
        return ENTRE_LES_MOTS.splitAsStream(texte.toLowerCase(Locale.ROOT))
                .filter(mot -> !NOMBRE.matcher(mot).matches())
                .collect(Collectors.toUnmodifiableSet());
    }
}

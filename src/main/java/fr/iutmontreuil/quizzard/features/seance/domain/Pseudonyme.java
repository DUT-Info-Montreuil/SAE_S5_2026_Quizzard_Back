package fr.iutmontreuil.quizzard.features.seance.domain;

import java.text.Normalizer;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pseudonyme d'un participant (objet de valeur). Un pseudonyme existant est toujours valide : il est nettoyé,
 * fait de 2 à 20 caractères, ne contient que des lettres (accents compris) et des chiffres, et au moins une lettre.
 * « 12345 », « Le petit » et « Jean-Paul » sont donc refusés.
 * <p>
 * Nettoyage ({@link #de(String)}), dans cet ordre : normalisation Unicode NFC, espaces de début et de fin retirés.
 * Une espace à l'intérieur reste et fait refuser le pseudonyme. La longueur compte des caractères Unicode, comme
 * {@code VARCHAR(20)} dans PostgreSQL. L'unicité se compare à l'identique : « Alice » et « alice » sont deux
 * pseudonymes (règle à valider avec le client, docs/DESIGN.md §4).
 * <p>
 * Le pseudonyme est une donnée personnelle : {@link #toString()} ne le montre pas, pour ne jamais le laisser
 * passer dans un log.
 */
public record Pseudonyme(String valeur) {

    public static final int LONGUEUR_MIN = 2;
    public static final int LONGUEUR_MAX = 20;

    /** Lettres de toutes les langues (et leurs accents combinants) et chiffres ; rien d'autre. */
    private static final Pattern CARACTERES_PERMIS = Pattern.compile("[\\p{L}\\p{M}\\p{Nd}]++");
    private static final Pattern UNE_LETTRE = Pattern.compile("\\p{L}");

    public Pseudonyme {
        if (valeur == null || !nettoyer(valeur).equals(valeur) || longueurInvalide(valeur) || !composeBien(valeur)) {
            throw new PseudonymeInvalideException();
        }
    }

    /**
     * Nettoie le texte saisi puis vérifie qu'il forme un pseudonyme valide.
     *
     * @throws PseudonymeInvalideException si le texte est absent, ne fait pas 2 à 20 caractères une fois nettoyé,
     *                                     contient autre chose que des lettres et des chiffres, ou aucune lettre
     */
    public static Pseudonyme de(String texte) {
        if (texte == null) {
            throw new PseudonymeInvalideException();
        }
        return new Pseudonyme(nettoyer(texte));
    }

    /**
     * Pseudonyme d'un quiz noté, où le champ peut rester vide.
     *
     * @return {@code null} si rien n'est saisi
     * @throws PseudonymeInvalideException si le texte saisi n'est pas un pseudonyme valide
     */
    public static Pseudonyme facultatif(String texte) {
        return texte == null || nettoyer(texte).isEmpty() ? null : de(texte);
    }

    /**
     * Premier nom libre parmi « Joueur1 », « Joueur2 »… pour l'étudiant d'un quiz noté qui n'a pas choisi de
     * pseudonyme. Jamais tiré de son identité : ce nom s'affiche devant la salle.
     */
    public static Pseudonyme attribuer(Set<String> pris) {
        int rang = 1;
        while (pris.contains("Joueur" + rang)) {
            rang++;
        }
        return new Pseudonyme("Joueur" + rang);
    }

    /**
     * Premier pseudonyme libre obtenu en ajoutant 2, 3, 4… à la fin de celui-ci, en raccourcissant la racine
     * pour rester à 20 caractères : « Alice » donne « Alice2 ». Si le raccourcissement retire toutes les lettres
     * (lettre seulement en fin de pseudonyme), la racine est prise à la fin du pseudonyme plutôt qu'au début.
     *
     * @param pris les pseudonymes déjà utilisés dans la séance (300 au plus)
     */
    public Pseudonyme proposerAlternative(Set<String> pris) {
        int longueur = valeur.codePointCount(0, valeur.length());
        for (int rang = 2; ; rang++) {
            String suffixe = Integer.toString(rang);
            int longueurRacine = Math.min(longueur, LONGUEUR_MAX - suffixe.length());
            String racine = valeur.substring(0, valeur.offsetByCodePoints(0, longueurRacine));
            if (!UNE_LETTRE.matcher(racine).find()) {
                racine = valeur.substring(valeur.offsetByCodePoints(valeur.length(), -longueurRacine));
            }
            String candidat = racine + suffixe;
            if (!pris.contains(candidat)) {
                return new Pseudonyme(candidat);
            }
        }
    }

    private static String nettoyer(String texte) {
        String normalise = Normalizer.normalize(texte, Normalizer.Form.NFC);
        int debut = 0;
        int fin = normalise.length();
        while (debut < fin && estEspace(normalise.codePointAt(debut))) {
            debut += Character.charCount(normalise.codePointAt(debut));
        }
        while (fin > debut && estEspace(normalise.codePointBefore(fin))) {
            fin -= Character.charCount(normalise.codePointBefore(fin));
        }
        return normalise.substring(debut, fin);
    }

    /** Espace ordinaire, insécable ou autre séparateur d'espace, tabulation, retour à la ligne. */
    private static boolean estEspace(int point) {
        return Character.isWhitespace(point) || Character.getType(point) == Character.SPACE_SEPARATOR;
    }

    private static boolean longueurInvalide(String texte) {
        int longueur = texte.codePointCount(0, texte.length());
        return longueur < LONGUEUR_MIN || longueur > LONGUEUR_MAX;
    }

    private static boolean composeBien(String texte) {
        return CARACTERES_PERMIS.matcher(texte).matches() && UNE_LETTRE.matcher(texte).find();
    }

    @Override
    public String toString() {
        return "Pseudonyme[masqué]";
    }
}

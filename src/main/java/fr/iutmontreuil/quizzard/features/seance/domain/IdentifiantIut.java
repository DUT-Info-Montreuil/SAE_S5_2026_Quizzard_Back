package fr.iutmontreuil.quizzard.features.seance.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Identifiant du compte de l'IUT (objet de valeur) : sans espace autour et en minuscules, pour que « ADupont » et
 * « adupont » désignent le même participant. Le format est à confirmer avec M. Groff.
 * <p>
 * C'est une donnée personnelle : {@link #toString()} ne le montre pas.
 */
public record IdentifiantIut(String valeur) {

    private static final Pattern FORME = Pattern.compile("[a-z0-9._-]{1,64}");

    public IdentifiantIut {
        if (valeur == null || !FORME.matcher(valeur).matches()) {
            throw IdentiteInvalideException.identifiant();
        }
    }

    /**
     * Nettoie le texte saisi puis vérifie sa forme.
     *
     * @throws IdentiteInvalideException si le texte est absent, dépasse 64 caractères ou contient autre chose que des
     *                                   lettres sans accent, des chiffres, des points et des tirets (haut ou bas)
     */
    public static IdentifiantIut de(String texte) {
        return new IdentifiantIut(texte == null ? null : texte.strip().toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return "IdentifiantIut[masqué]";
    }
}

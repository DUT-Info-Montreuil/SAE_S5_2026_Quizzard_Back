package fr.iutmontreuil.quizzard.features.seance.domain;

import java.util.regex.Pattern;

/**
 * Identité d'un participant à un quiz noté (objet de valeur).
 * <ul>
 *   <li>{@link #verifiee} : lue dans l'annuaire, après contrôle du mot de passe ;</li>
 *   <li>{@link #declaree} : saisie dans le formulaire de secours quand l'annuaire ne répond pas, donc non prouvée.</li>
 * </ul>
 * {@link #toString()} ne montre rien : ce sont des données personnelles.
 */
public record IdentiteParticipant(IdentifiantIut identifiant, String nom, String prenom, boolean verifiee) {

    public static final int LONGUEUR_MAX = 100;

    private static final Pattern CARACTERE_DE_CONTROLE = Pattern.compile("\\p{Cc}");

    /** Identité de l'annuaire, reprise telle quelle ; un nom de plus de 100 caractères est coupé (taille en base). */
    public static IdentiteParticipant verifiee(IdentifiantIut identifiant, String nom, String prenom) {
        return new IdentiteParticipant(identifiant, couper(nom), couper(prenom), true);
    }

    /**
     * Identité déclarée par l'étudiant ; le prénom est facultatif.
     *
     * @throws IdentiteInvalideException si le nom est vide, ou si le nom ou le prénom dépasse 100 caractères ou contient
     *                                   un caractère de contrôle
     */
    public static IdentiteParticipant declaree(IdentifiantIut identifiant, String nom, String prenom) {
        String nomSaisi = nettoyer(nom);
        if (nomSaisi == null) {
            throw IdentiteInvalideException.nom();
        }
        return new IdentiteParticipant(identifiant, nomSaisi, nettoyer(prenom), false);
    }

    /** Texte sans espace autour, ou {@code null} s'il est vide. */
    private static String nettoyer(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String nettoye = texte.strip();
        if (nettoye.length() > LONGUEUR_MAX || CARACTERE_DE_CONTROLE.matcher(nettoye).find()) {
            throw IdentiteInvalideException.nom();
        }
        return nettoye;
    }

    private static String couper(String texte) {
        return texte == null || texte.length() <= LONGUEUR_MAX ? texte : texte.substring(0, LONGUEUR_MAX);
    }

    @Override
    public String toString() {
        return "IdentiteParticipant[masquée]";
    }
}

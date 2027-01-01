package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Fichier CSV des résultats d'une séance (UC18) : une ligne d'en-tête, puis une ligne par participant dans l'ordre du
 * rang de E10. Séparateur « ; », lignes terminées par CRLF. L'identité n'a de colonnes que pour un quiz noté.
 *
 * @param nomFichier lettres sans accent, chiffres et tirets, donc sans risque dans un en-tête HTTP
 * @param contenu    texte du fichier, sans BOM ; contient des pseudonymes et des identités
 */
public record ExportCsv(String nomFichier, String contenu) {

    static final int TAILLE_MAX_ENONCE = 60;

    private static final String SEPARATEUR = ";";
    private static final String FIN_DE_LIGNE = "\r\n";
    /** Marque d'ordre des octets : Excel reconnaît l'UTF-8 et affiche les accents. */
    private static final String BOM = "\uFEFF";
    /** Premiers caractères qu'un tableur peut lire comme le début d'une formule. */
    private static final String DEBUTS_DE_FORMULE = "=+-@\t\r";

    /** Met les résultats en forme. Fonction pure : aucun accès à la base. */
    public static ExportCsv de(ResultatsSeance resultats) {
        boolean estNote = resultats.seance().estNote();
        ResultatSession resultat = resultats.resultat();
        StringBuilder contenu = new StringBuilder();
        ajouterLigne(contenu, entete(estNote, resultat.questions()));
        resultat.participants().forEach(p -> ajouterLigne(contenu, ligne(estNote, p)));
        return new ExportCsv(nomFichier(resultats), contenu.toString());
    }

    /** Corps de la réponse HTTP : UTF-8 précédé du BOM (EF BB BF). */
    public byte[] octets() {
        return (BOM + contenu).getBytes(StandardCharsets.UTF_8);
    }

    /** Le contenu (pseudonymes, identités) ne doit jamais arriver dans un log. */
    @Override
    public String toString() {
        return "ExportCsv[masqué]";
    }

    private static List<String> entete(boolean estNote, List<ResultatQuestion> questions) {
        List<String> titres = new ArrayList<>();
        titres.add("Rang");
        if (estNote) {
            titres.addAll(List.of("Nom", "Prénom", "Identifiant", "Identité vérifiée"));
        }
        titres.add("Pseudo");
        questions.forEach(q -> titres.add(texte("Q" + q.position() + " - " + enonceAbrege(q.enonce()))));
        titres.add("Total");
        return titres;
    }

    private static List<String> ligne(boolean estNote, ResultatParticipant participant) {
        List<String> valeurs = new ArrayList<>();
        valeurs.add(String.valueOf(participant.rang()));
        if (estNote) {
            IdentiteEtudiant identite = participant.identite();
            valeurs.add(identite == null ? "" : texte(identite.nom()));
            valeurs.add(identite == null ? "" : texte(identite.prenom()));
            valeurs.add(identite == null ? "" : texte(identite.identifiant()));
            valeurs.add(participant.identiteVerifiee() ? "oui" : "non");
        }
        valeurs.add(texte(participant.pseudonyme()));
        participant.points().forEach(p -> valeurs.add(String.valueOf(p.points())));
        valeurs.add(String.valueOf(participant.total()));
        return valeurs;
    }

    private static void ajouterLigne(StringBuilder contenu, List<String> valeurs) {
        contenu.append(String.join(SEPARATEUR, valeurs)).append(FIN_DE_LIGNE);
    }

    /** Retours à la ligne remplacés par des espaces, puis 60 caractères au plus suivis de « … ». */
    private static String enonceAbrege(String enonce) {
        String uneLigne = enonce.replaceAll("\\R", " ");
        // En points de code : un caractère hors du plan de base (émoji) n'est jamais coupé en deux.
        if (uneLigne.codePointCount(0, uneLigne.length()) <= TAILLE_MAX_ENONCE) {
            return uneLigne;
        }
        return uneLigne.substring(0, uneLigne.offsetByCodePoints(0, TAILLE_MAX_ENONCE)) + "…";
    }

    /**
     * Valeur de texte prête à écrire : neutralisée par une apostrophe si un tableur pouvait la lire comme une formule
     * (un nom ou un identifiant non vérifié est saisi par l'étudiant), puis mise entre guillemets si besoin.
     */
    private static String texte(String valeur) {
        if (valeur == null || valeur.isEmpty()) {
            return "";
        }
        String sure = DEBUTS_DE_FORMULE.indexOf(valeur.charAt(0)) >= 0 ? "'" + valeur : valeur;
        boolean aProteger = sure.chars().anyMatch(c -> c == ';' || c == '"' || c == '\n' || c == '\r');
        return aProteger ? '"' + sure.replace("\"", "\"\"") + '"' : sure;
    }

    /** {@code resultats-quiz-1-2026-10-06.csv}, avec {@code -provisoire} s'il reste des réponses à examiner. */
    private static String nomFichier(ResultatsSeance resultats) {
        SeanceConsultee seance = resultats.seance();
        List<String> parties = new ArrayList<>();
        parties.add("resultats");
        parties.add(sansAccentNiEspace(seance.titreQuiz()));
        parties.add(seance.dateCloture() == null ? "" : seance.dateCloture().toLocalDate().toString());
        if (seance.estNote() && resultats.resultat().nbReponsesAExaminer() > 0) {
            parties.add("provisoire");
        }
        return parties.stream().filter(p -> !p.isEmpty()).collect(Collectors.joining("-")) + ".csv";
    }

    private static String sansAccentNiEspace(String titre) {
        return Normalizer.normalize(titre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }
}

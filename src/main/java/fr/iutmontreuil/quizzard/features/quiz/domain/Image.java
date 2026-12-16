package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Image illustrant une question (UC4), affichée sur l'écran projeté et sur les téléphones. Elle est d'abord
 * téléversée sans question ({@code idQuestion} nul : orpheline), puis rattachée à une question par l'enregistrement
 * de son contenu. Une image remplacée ou retirée redevient orpheline (UC19, UC20).
 *
 * @param nomFichier     nom d'origine, gardé pour l'administration ; jamais journalisé
 * @param cheminStockage chemin relatif dans le dossier de stockage, hors de l'espace public
 * @param empreinte      SHA-256 du fichier enregistré
 */
public record Image(Long idImage, Long idEnseignant, Long idQuestion, String nomFichier, String cheminStockage,
                    String typeMime, long tailleOctets, int largeur, int hauteur, String empreinte,
                    LocalDateTime dateAjout) {

    /** Taille maximale du fichier reçu (cahier des charges, à valider avec le client). */
    public static final long TAILLE_MAX_OCTETS = 2L * 1024 * 1024;
    /** Largeur maximale de l'image enregistrée : au-delà, elle est réduite en gardant ses proportions. */
    public static final int LARGEUR_MAX = 1920;
    /** Longueur de la colonne {@code nom_fichier}. */
    public static final int NOM_FICHIER_MAX = 255;

    public Image {
        Objects.requireNonNull(idEnseignant);
        Objects.requireNonNull(typeMime);
        if (largeur <= 0 || hauteur <= 0) {
            throw new IllegalArgumentException("dimensions positives attendues");
        }
    }

    /**
     * Contrôle la taille réelle du fichier reçu, avant tout décodage.
     *
     * @throws ImageIllisibleException        fichier vide
     * @throws ImageTropVolumineuseException  fichier de plus de 2 Mo
     */
    public static void controler(long tailleOctets) {
        if (tailleOctets <= 0) {
            throw new ImageIllisibleException();
        }
        if (tailleOctets > TAILLE_MAX_OCTETS) {
            throw new ImageTropVolumineuseException();
        }
    }

    /** Image téléversée, pas encore enregistrée ni rattachée à une question. */
    public static Image nouvelle(Long idEnseignant, String nomFichier, String cheminStockage, String typeMime,
                                 long tailleOctets, int largeur, int hauteur, String empreinte,
                                 LocalDateTime dateAjout) {
        return new Image(null, idEnseignant, null, nettoyerNom(nomFichier), cheminStockage, typeMime, tailleOctets,
                largeur, hauteur, empreinte, dateAjout);
    }

    /** Copie de cette image, avec son propre fichier, pour la copie d'une question verrouillée (UC4). */
    public Image copie(String nouveauChemin, LocalDateTime dateAjout) {
        return new Image(null, idEnseignant, null, nomFichier, nouveauChemin, typeMime, tailleOctets, largeur,
                hauteur, empreinte, dateAjout);
    }

    /** Vrai si l'image illustre déjà une question autre que celle-ci. */
    public boolean estRattacheeAUneAutreQue(Long idQuestionVisee) {
        return idQuestion != null && !idQuestion.equals(idQuestionVisee);
    }

    private static String nettoyerNom(String nomFichier) {
        String nom = nomFichier == null || nomFichier.isBlank() ? "image" : nomFichier.strip();
        return nom.length() > NOM_FICHIER_MAX ? nom.substring(0, NOM_FICHIER_MAX) : nom;
    }
}

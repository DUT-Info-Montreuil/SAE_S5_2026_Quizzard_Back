package fr.iutmontreuil.quizzard.features.seance.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Contenu de réponse incohérent avec la question : 422 {@code REPONSE_INVALIDE}. Chaque cause nomme le champ fautif
 * ({@code champs.<champ>}) et dit ce qui ne va pas (QUIZZARD-85). Le message ne recopie jamais le contenu reçu (texte
 * de l'étudiant).
 */
public class ReponseInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "REPONSE_INVALIDE";

    /** Contenu qui ne correspond pas au type de la question : aucun champ précis. */
    public ReponseInvalideException() {
        super("Réponse incomplète, vérifie ta saisie.");
    }

    private ReponseInvalideException(String champ, String message) {
        super(champ, message);
    }

    /** QCM sans proposition cochée. */
    public static ReponseInvalideException aucuneProposition() {
        return new ReponseInvalideException("idPropositions", "Choisis au moins une réponse.");
    }

    /** Proposition qui n'est pas de cette question, ou cochée deux fois. */
    public static ReponseInvalideException propositionInconnue() {
        return new ReponseInvalideException("idPropositions",
                "Une des réponses choisies n'existe pas pour cette question.");
    }

    /** Plusieurs propositions pour une question à une seule bonne réponse. */
    public static ReponseInvalideException uneSeuleProposition() {
        return new ReponseInvalideException("idPropositions", "Une seule réponse est possible pour cette question.");
    }

    /** Points à relier sans aucun lien. */
    public static ReponseInvalideException aucunLien() {
        return new ReponseInvalideException("liens", "Relie au moins un élément.");
    }

    /** Élément qui n'est pas de cette question, ou relié deux fois. */
    public static ReponseInvalideException lienInvalide() {
        return new ReponseInvalideException("liens", "Chaque élément de cette question se relie une seule fois.");
    }

    /** Réponse libre absente ou faite d'espaces. */
    public static ReponseInvalideException texteVide() {
        return new ReponseInvalideException("texteLibre", "Ta réponse est vide.");
    }

    /** Réponse libre trop longue. */
    public static ReponseInvalideException texteTropLong() {
        return new ReponseInvalideException("texteLibre",
                "Ta réponse dépasse " + TexteReponse.LONGUEUR_MAX + " caractères.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

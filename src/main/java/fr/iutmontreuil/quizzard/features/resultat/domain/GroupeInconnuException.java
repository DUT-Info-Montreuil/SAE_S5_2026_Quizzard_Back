package fr.iutmontreuil.quizzard.features.resultat.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Une décision vise un texte qui ne correspond à aucun groupe de réponses : 422 {@code GROUPE_INCONNU} (UC16). Le
 * message ne cite jamais le texte, qui est une réponse d'étudiant.
 */
public class GroupeInconnuException extends ExceptionDonneesInvalides {

    public static final String CODE = "GROUPE_INCONNU";

    public GroupeInconnuException() {
        super("Les réponses ont changé : rechargez la page.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

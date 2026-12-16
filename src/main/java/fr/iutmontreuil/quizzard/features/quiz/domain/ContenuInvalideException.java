package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Contenu d'une question refusé (UC4) : énoncé, libellé ou élément trop long ou vide, trop d'éléments, doublon, liste
 * d'un autre type. 422 {@code CONTENU_INVALIDE}, sur le champ fautif ({@code propositions[3].libelle} par exemple),
 * que l'éditeur E3 affiche sous l'élément concerné.
 */
public class ContenuInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "CONTENU_INVALIDE";

    public ContenuInvalideException(String champ, String message) {
        super(champ, message);
    }

    @Override
    public String code() {
        return CODE;
    }
}

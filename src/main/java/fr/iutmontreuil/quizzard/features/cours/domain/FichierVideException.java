package fr.iutmontreuil.quizzard.features.cours.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Fichier reçu vide (0 octet) : 422 {@code FICHIER_VIDE} sur le champ {@code fichier} (QUIZZARD-59). Le type n'est pas
 * en cause, c'est le contenu qui manque : pas de 415.
 */
public class FichierVideException extends ExceptionDonneesInvalides {

    public FichierVideException() {
        super("fichier", "Le fichier est vide.");
    }

    @Override
    public String code() {
        return "FICHIER_VIDE";
    }
}

package fr.iutmontreuil.quizzard.features.cours.application.dto;

import java.io.InputStream;

/**
 * Données reçues pour importer une nouvelle version d'un cours (UC6).
 *
 * @param nomFichier nom d'origine annoncé par le navigateur, peut-être {@code null}
 * @param contenu    octets du fichier ; l'appelant ferme le flux
 */
public record ImporterVersionDto(Long idCours, String nomFichier, InputStream contenu) {

    @Override
    public String toString() {
        // Pas de nom de fichier dans les logs.
        return "ImporterVersionDto[idCours=" + idCours + "]";
    }
}

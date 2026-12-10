package fr.iutmontreuil.quizzard.features.seance.application.port;

/**
 * Graine secrète qui mélange les colonnes d'une question « points à relier » dans une séance (voir
 * {@link fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier}). Elle ne sort jamais du serveur.
 */
public interface GrainesDeMelange {

    long graine(Long idSession, Long idQuestion);
}

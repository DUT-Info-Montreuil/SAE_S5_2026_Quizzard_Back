package fr.iutmontreuil.quizzard.features.administration.application.port;

import java.util.List;

import fr.iutmontreuil.quizzard.features.administration.domain.FichierDisque;
import fr.iutmontreuil.quizzard.features.administration.domain.Volume;
import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;

/** Lecture du dossier de stockage et du disque qui le porte. */
public interface ParcoursStockage {

    /** @throws StockageFichierException si le dossier est illisible */
    Volume volume();

    /**
     * Fichiers du dossier, sous-dossiers compris, sans suivre les liens symboliques. Un fichier supprimé pendant la
     * lecture est ignoré.
     *
     * @throws StockageFichierException si le dossier est illisible
     */
    List<FichierDisque> fichiers();
}

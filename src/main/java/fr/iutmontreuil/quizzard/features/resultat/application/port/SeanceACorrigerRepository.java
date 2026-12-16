package fr.iutmontreuil.quizzard.features.resultat.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceACorriger;

/** Séance vue par la correction des réponses libres (UC16), lue dans les tables de la séance par SQL. */
public interface SeanceACorrigerRepository {

    /**
     * Séance avec son enseignant et son état, verrouillée jusqu'à la fin de la transaction
     * ({@code SELECT … FOR UPDATE}) : deux enregistrements simultanés passent l'un après l'autre.
     *
     * @return vide si la séance n'existe pas ou a été purgée
     */
    Optional<SeanceACorriger> trouverPourCorrection(Long idSession);

    /** Même lecture, sans verrou : lecture des groupes et test d'un motif. */
    Optional<SeanceACorriger> trouverPourLecture(Long idSession);
}

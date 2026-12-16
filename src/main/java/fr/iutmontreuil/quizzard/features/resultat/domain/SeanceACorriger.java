package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.Objects;

import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/** Séance vue par la correction des réponses libres (UC16) : son enseignant et son état. */
public record SeanceACorriger(Long idSession, Long idEnseignant, EtatSession etat) {

    public SeanceACorriger {
        Objects.requireNonNull(idSession);
        Objects.requireNonNull(idEnseignant);
        Objects.requireNonNull(etat);
    }

    /**
     * La correction se fait après la séance, jamais pendant, et seulement par son enseignant.
     *
     * @throws AccesSeanceRefuseException  séance d'un autre enseignant (403)
     * @throws SeanceNonTermineeException séance pas encore clôturée (409)
     */
    public void verifierCorrigeable(Long idEnseignantConnecte) {
        if (!idEnseignant.equals(idEnseignantConnecte)) {
            throw new AccesSeanceRefuseException();
        }
        if (etat != EtatSession.CLOTUREE) {
            throw new SeanceNonTermineeException();
        }
    }
}

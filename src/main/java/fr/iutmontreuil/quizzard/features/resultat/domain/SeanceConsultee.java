package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.time.LocalDateTime;
import java.util.Objects;

import fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;

/**
 * Séance dont l'enseignant consulte les résultats (UC17) : son enseignant (celui du cours du quiz joué), son état et
 * ce qu'en affiche l'en-tête de E10.
 *
 * @param estNote mode noté de la séance, figé au lancement
 */
public record SeanceConsultee(Long idSession, Long idEnseignant, String titreQuiz, LocalDateTime dateCloture,
                              boolean estNote, EtatSession etat) {

    public SeanceConsultee {
        Objects.requireNonNull(idSession);
        Objects.requireNonNull(idEnseignant);
        Objects.requireNonNull(etat);
    }

    /**
     * Seul l'enseignant de la séance consulte ses résultats, et seulement une fois la séance terminée : avant, ils
     * seraient incomplets (ils se suivent en direct sur E5). Même ordre de contrôle que la correction (UC16).
     *
     * @throws AccesSeanceRefuseException  séance d'un autre enseignant (403)
     * @throws SeanceNonTermineeException séance pas encore clôturée (409)
     */
    public void verifierConsultable(Long idEnseignantConnecte) {
        if (!idEnseignant.equals(idEnseignantConnecte)) {
            throw new AccesSeanceRefuseException();
        }
        if (etat != EtatSession.CLOTUREE) {
            throw SeanceNonTermineeException.pourConsultation();
        }
    }
}

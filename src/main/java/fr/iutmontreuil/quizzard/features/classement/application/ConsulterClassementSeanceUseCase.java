package fr.iutmontreuil.quizzard.features.classement.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementSeanceRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.SeanceAClasser;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * Classement projeté d'une séance (écran E6, UC11 et UC12) : à l'ouverture de l'écran et pour le relire si la
 * connexion temps réel est perdue. Réservé à l'enseignant propriétaire de la séance.
 */
@Service
public class ConsulterClassementSeanceUseCase {

    private final EnseignantConnecte enseignant;
    private final ClassementSeanceRepository seances;

    public ConsulterClassementSeanceUseCase(EnseignantConnecte enseignant, ClassementSeanceRepository seances) {
        this.enseignant = enseignant;
        this.seances = seances;
    }

    /**
     * @throws SeanceIntrouvableException                                                 séance inconnue (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException autre enseignant (403)
     */
    @Transactional(readOnly = true)
    public ClassementProjete executer(Long idSession) {
        Long idEnseignant = enseignant.idEnseignant();
        SeanceAClasser seance = seances.trouver(idSession).orElseThrow(SeanceIntrouvableException::new);
        seance.verifierProprietaire(idEnseignant);
        return ClassementProjete.calculer(seance, seances.scores(seance.idSession(), seance.idQuestionOuverte(),
                seance.idQuestionDerniereCloture()));
    }
}

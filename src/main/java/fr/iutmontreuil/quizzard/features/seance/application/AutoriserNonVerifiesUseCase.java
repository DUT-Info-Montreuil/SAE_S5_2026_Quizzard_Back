package fr.iutmontreuil.quizzard.features.seance.application;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.seance.application.dto.DeroulementSeance;
import fr.iutmontreuil.quizzard.features.seance.application.port.SeanceAnimeeRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceAnimee;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * « Autoriser les entrées non vérifiées » (UC15, écran E5) : l'enseignant laisse entrer les étudiants sans mot de
 * passe tant que l'annuaire ne répond pas, ou retire cette autorisation.
 */
@Service
public class AutoriserNonVerifiesUseCase {

    private final AccesSeance acces;
    private final SeanceAnimeeRepository seances;
    private final VueEnseignant vue;
    private final JournalEvenements journal;

    AutoriserNonVerifiesUseCase(AccesSeance acces, SeanceAnimeeRepository seances, VueEnseignant vue,
                                JournalEvenements journal) {
        this.acces = acces;
        this.seances = seances;
        this.vue = vue;
        this.journal = journal;
    }

    /**
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException séance inconnue (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException autre enseignant (403)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.SeanceTermineeException    séance close (409)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.CompteInutileException     quiz non noté (409)
     */
    @Transactional
    public DeroulementSeance executer(Long idSession, Long idEnseignant, boolean autorise) {
        SeanceAnimee seance = acces.pourModification(idSession, idEnseignant);
        if (seance.autoriserNonVerifies(autorise)) {
            seances.mettreAJour(seance);
            journal.actionSensible("mode_non_verifie_modifie", Map.of("cible", idSession, "autorise", autorise));
        }
        return vue.decrire(seance, acces.quizDe(seance));
    }
}

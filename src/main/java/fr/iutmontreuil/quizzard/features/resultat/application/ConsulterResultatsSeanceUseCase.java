package fr.iutmontreuil.quizzard.features.resultat.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.resultat.application.port.ResultatRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatSession;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatsSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceConsultee;
import fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;

/**
 * UC17, résultats détaillés d'une séance terminée (E10, éléments 2 et 3) : par question, par participant et cartes
 * de synthèse. Ne modifie rien et n'est pas une action sensible ; pas de cache, car un score peut changer après une
 * correction (UC16).
 */
@Service
public class ConsulterResultatsSeanceUseCase {

    private final ResultatRepository resultats;
    private final EnseignantConnecte enseignant;

    ConsulterResultatsSeanceUseCase(ResultatRepository resultats, EnseignantConnecte enseignant) {
        this.resultats = resultats;
        this.enseignant = enseignant;
    }

    /**
     * @throws SeanceIntrouvableException                                                    inconnue ou purgée (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException    autre enseignant (403)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.SeanceNonTermineeException pas clôturée (409)
     */
    @Transactional(readOnly = true)
    public ResultatsSeance executer(Long idSession) {
        SeanceConsultee seance = resultats.trouverSeance(idSession).orElseThrow(SeanceIntrouvableException::new);
        seance.verifierConsultable(enseignant.idEnseignant());
        return new ResultatsSeance(seance, ResultatSession.calculer(seance, resultats.listerQuestions(idSession),
                resultats.listerParticipants(idSession), resultats.listerReponses(idSession)));
    }
}

package fr.iutmontreuil.quizzard.features.resultat.application;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.seance.domain.Motif;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;

/**
 * UC16, test d'un motif supplémentaire : renvoie les groupes « à examiner » qu'il accepte, avec le même moteur à
 * temps linéaire et les mêmes limites que les motifs de la question. Rien n'est écrit ; ce sont les décisions
 * enregistrées ensuite qui font foi.
 */
@Service
public class TesterMotifUseCase {

    private final AccesCorrection acces;
    private final VerificateurMotif verificateur;

    TesterMotifUseCase(AccesCorrection acces, VerificateurMotif verificateur) {
        this.acces = acces;
        this.verificateur = verificateur;
    }

    /**
     * @return textes normalisés des groupes à examiner acceptés par le motif
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.MotifInvalideException motif trop long ou invalide (422)
     */
    @Transactional(readOnly = true)
    public List<String> executer(Long idSession, Long idQuestion, Long idEnseignant, Motif motif) {
        return acces.pourLecture(idSession, idQuestion, idEnseignant).groupesAcceptes(motif, verificateur);
    }
}

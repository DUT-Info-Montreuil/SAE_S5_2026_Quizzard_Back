package fr.iutmontreuil.quizzard.features.resultat.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.resultat.application.dto.ReponsesLibresACorriger;

/**
 * UC16, ouverture de la vue de correction (E11) : énoncé, motifs et groupes de réponses identiques d'une question à
 * réponse libre, avec leur statut et la décision déjà prise. Mêmes contrôles que l'enregistrement, sans écriture.
 */
@Service
public class LireReponsesLibresUseCase {

    private final AccesCorrection acces;

    LireReponsesLibresUseCase(AccesCorrection acces) {
        this.acces = acces;
    }

    @Transactional(readOnly = true)
    public ReponsesLibresACorriger executer(Long idSession, Long idQuestion, Long idEnseignant) {
        return ReponsesLibresACorriger.de(idSession, acces.pourLecture(idSession, idQuestion, idEnseignant));
    }
}

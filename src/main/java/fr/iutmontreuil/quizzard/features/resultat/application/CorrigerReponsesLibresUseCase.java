package fr.iutmontreuil.quizzard.features.resultat.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrectionEnregistree;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.CorrigerReponsesDto;
import fr.iutmontreuil.quizzard.features.resultat.application.dto.ScoreModifie;
import fr.iutmontreuil.quizzard.features.resultat.application.port.CorrectionRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ParticipantScoreRepository;
import fr.iutmontreuil.quizzard.features.resultat.application.port.ReponseLibreRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.Correction;
import fr.iutmontreuil.quizzard.features.resultat.domain.CorrectionQuestion;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatCorrection;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC16 « Corriger les réponses libres », bouton « Enregistrer et recalculer » : vérifie la séance et la question,
 * applique les décisions aux groupes de réponses, enregistre les décisions, les réponses modifiées et les scores
 * recalculés, puis trace l'action sensible {@code reponses_libres_corrigees}.
 * <p>
 * Tout ou rien, dans une seule transaction : toutes les décisions sont contrôlées avant la première écriture, et la
 * ligne de la séance est verrouillée, si bien que deux enregistrements simultanés passent l'un après l'autre.
 */
@Service
public class CorrigerReponsesLibresUseCase {

    private final AccesCorrection acces;
    private final ReponseLibreRepository reponses;
    private final CorrectionRepository corrections;
    private final ParticipantScoreRepository scores;
    private final JournalEvenements journal;
    private final Clock horloge;

    CorrigerReponsesLibresUseCase(AccesCorrection acces, ReponseLibreRepository reponses,
                                  CorrectionRepository corrections, ParticipantScoreRepository scores,
                                  JournalEvenements journal, Clock horloge) {
        this.acces = acces;
        this.reponses = reponses;
        this.corrections = corrections;
        this.scores = scores;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.SeanceIntrouvableException     séance inconnue (404)
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.AccesSeanceRefuseException     autre enseignant (403)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.SeanceNonTermineeException  séance ouverte (409)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.QuestionIntrouvableException hors séance (404)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.QuestionNonLibreException   pas libre (422)
     * @throws fr.iutmontreuil.quizzard.features.resultat.domain.GroupeInconnuException      groupe inconnu (422)
     */
    @Transactional
    public CorrectionEnregistree executer(CorrigerReponsesDto dto) {
        CorrectionQuestion correction = acces.pourCorrection(dto.idSession(), dto.idQuestion(), dto.idEnseignant());
        ResultatCorrection resultat = correction.appliquer(dto.decisions(), dto.idEnseignant(),
                LocalDateTime.now(horloge));

        List<Correction> enregistrees = corrections.enregistrer(resultat.corrections());
        resultat.lier(enregistrees);
        reponses.mettreAJour(resultat.reponsesModifiees());
        List<ScoreModifie> scoresModifies = scores.recalculerScores(dto.idSession());

        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("cible", dto.idSession());
        champs.put("idQuestion", dto.idQuestion());
        champs.put("nbGroupes", enregistrees.size());
        champs.put("nbReponses", resultat.reponsesModifiees().size());
        champs.put("nbParticipantsModifies", scoresModifies.size());
        journal.actionSensible("reponses_libres_corrigees", champs);
        return new CorrectionEnregistree(enregistrees.size(), resultat.reponsesModifiees().size(),
                resultat.resteAExaminer(), scoresModifies);
    }
}

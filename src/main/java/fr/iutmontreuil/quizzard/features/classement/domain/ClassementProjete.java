package fr.iutmontreuil.quizzard.features.classement.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.ScoreParticipant;

/**
 * Classement d'une séance projeté sur l'écran E6 (UC11, UC12). Il n'est pas stocké : il se calcule à la lecture,
 * à la dernière question close, avec la règle de la séance ({@link ClassementDeSeance} : score décroissant, puis
 * rang partagé entre ex aequo et rang suivant sauté, 1, 2, 2, 4 ; ex aequo dans l'ordre alphabétique des
 * pseudonymes). Pendant une question ouverte, ses points ne comptent pas encore.
 *
 * @param position           position de la dernière question close (0 avant la première clôture)
 * @param cumule             toujours faux : le classement cumulé de plusieurs quiz viendra avec l'UC10
 * @param nombreParticipants participants entrés dans la séance
 * @param lignes             triées par rang ; vide tant qu'aucune question n'est close
 */
public record ClassementProjete(String titre, int position, boolean cumule, int nombreParticipants,
                                List<LigneClassement> lignes) {

    public ClassementProjete {
        lignes = List.copyOf(lignes);
    }

    public static ClassementProjete calculer(SeanceAClasser seance, List<ScoreAClasser> scores) {
        int position = seance.positionDerniereCloture();
        if (position == 0) {
            return new ClassementProjete(seance.titreQuiz(), 0, false, scores.size(), List.of());
        }
        Map<Long, ClassementDeSeance.Rang> rangs = ClassementDeSeance.apresQuestion(
                scores.stream().map(ClassementProjete::aLaDerniereCloture).toList(), position == 1);
        Map<Long, ScoreAClasser> parParticipant = scores.stream()
                .collect(Collectors.toMap(ScoreAClasser::idParticipant, Function.identity()));
        List<LigneClassement> lignes = rangs.entrySet().stream()
                .map(e -> {
                    ScoreAClasser score = parParticipant.get(e.getKey());
                    return new LigneClassement(e.getValue().rang(), score.pseudonyme(),
                            score.scoreTotal() - score.pointsQuestionOuverte(), e.getValue().evolution());
                })
                .sorted(Comparator.comparingInt(LigneClassement::rang)
                        .thenComparing(LigneClassement::pseudonyme, ClassementDeSeance.ORDRE_DES_PSEUDONYMES))
                .toList();
        return new ClassementProjete(seance.titreQuiz(), position, false, scores.size(), lignes);
    }

    /** Score ramené à la dernière clôture : la question encore ouverte ne compte pas (partagé avec RangParticipant). */
    static ScoreParticipant aLaDerniereCloture(ScoreAClasser s) {
        return new ScoreParticipant(s.idParticipant(), s.pseudonyme(), s.scoreTotal() - s.pointsQuestionOuverte(),
                s.tempsTotalMs() - s.tempsQuestionOuverteMs(), s.dateEntree(), s.aReponduDerniereCloture(),
                s.pointsDerniereCloture(), s.tempsDerniereClotureMs());
    }
}

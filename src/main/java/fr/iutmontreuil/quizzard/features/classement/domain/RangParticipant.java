package fr.iutmontreuil.quizzard.features.classement.domain;

import java.util.List;
import java.util.Map;

import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantInvalideException;

/**
 * Ligne d'un seul participant, sans rien des autres : ce que l'étudiant relit sur E9 (UC12, « l'étudiant ne voit que
 * son propre rang »). Même calcul que le classement projeté ({@link ClassementProjete}) et que le message
 * {@code /user/queue/resultat} envoyé à la clôture ({@link ClassementDeSeance}) : la reprise renvoie ce que ce
 * message a apporté.
 *
 * @param position           position de la dernière question close, 0 si aucune ne l'est
 * @param rang               rang du participant, ou {@code null} avant la clôture de la première question
 * @param nombreParticipants participants entrés dans la séance, y compris ceux qui n'ont pas répondu
 * @param evolution          places gagnées (positif) ou perdues (négatif) depuis la question close précédente
 * @param points             points obtenus à la dernière question close
 * @param scoreTotal         score à la dernière question close (la question encore ouverte ne compte pas)
 */
public record RangParticipant(int position, Integer rang, int nombreParticipants, int evolution, int points,
                              int scoreTotal) {

    /**
     * @throws ParticipantInvalideException si le participant n'est pas dans {@code scores} (autre séance)
     */
    public static RangParticipant calculer(SeanceAClasser seance, List<ScoreAClasser> scores, Long idParticipant) {
        ScoreAClasser moi = scores.stream()
                .filter(s -> s.idParticipant().equals(idParticipant))
                .findFirst()
                .orElseThrow(ParticipantInvalideException::new);
        int scoreTotal = moi.scoreTotal() - moi.pointsQuestionOuverte();
        int position = seance.positionDerniereCloture();
        if (position == 0) {
            return new RangParticipant(0, null, scores.size(), 0, 0, scoreTotal);
        }
        Map<Long, ClassementDeSeance.Rang> rangs = ClassementDeSeance.apresQuestion(
                scores.stream().map(ClassementProjete::aLaDerniereCloture).toList(), position == 1);
        ClassementDeSeance.Rang rang = rangs.get(idParticipant);
        return new RangParticipant(position, rang.rang(), scores.size(), rang.evolution(),
                moi.pointsDerniereCloture(), scoreTotal);
    }
}

package fr.iutmontreuil.quizzard.features.resultat.application.dto;

/** Score d'un participant changé par une correction, pour l'élément « Effet sur les scores » de E11. */
public record ScoreModifie(Long idParticipant, String pseudonyme, int ancienScore, int nouveauScore) {

    /** Sans le pseudonyme, donnée personnelle. */
    @Override
    public String toString() {
        return "ScoreModifie[idParticipant=" + idParticipant + ", ancienScore=" + ancienScore + ", nouveauScore="
                + nouveauScore + "]";
    }
}

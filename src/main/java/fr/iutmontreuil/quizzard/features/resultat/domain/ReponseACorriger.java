package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.Objects;

import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;

/**
 * Réponse libre d'un participant, vue par la correction (UC16). Les points calculés à la réception
 * ({@code points_calcules}) ne sont pas portés ici : ils ne changent jamais.
 */
public class ReponseACorriger {

    private final Long idReponse;
    private final Long idParticipant;
    private final String texteNormalise;
    private final long tempsReponseMs;
    private int pointsFinaux;
    private StatutCorrection statut;
    private Long idCorrection;

    public ReponseACorriger(Long idReponse, Long idParticipant, String texteNormalise, long tempsReponseMs,
                            int pointsFinaux, StatutCorrection statut, Long idCorrection) {
        this.idReponse = Objects.requireNonNull(idReponse);
        this.idParticipant = Objects.requireNonNull(idParticipant);
        this.texteNormalise = Objects.requireNonNull(texteNormalise);
        this.tempsReponseMs = tempsReponseMs;
        this.pointsFinaux = pointsFinaux;
        this.statut = Objects.requireNonNull(statut);
        this.idCorrection = idCorrection;
    }

    /**
     * Applique la décision de l'enseignant et les points qui en découlent.
     *
     * @return vrai si le statut ou les points finaux ont changé
     */
    public boolean appliquer(Decision decision, int points) {
        StatutCorrection nouveau = decision.statut();
        if (statut == nouveau && pointsFinaux == points) {
            return false;
        }
        statut = nouveau;
        pointsFinaux = points;
        return true;
    }

    /** Relie la réponse à la décision enregistrée pour son groupe. */
    public void lier(Long idCorrectionEnregistree) {
        this.idCorrection = Objects.requireNonNull(idCorrectionEnregistree);
    }

    public Long idReponse() {
        return idReponse;
    }

    public Long idParticipant() {
        return idParticipant;
    }

    public String texteNormalise() {
        return texteNormalise;
    }

    public long tempsReponseMs() {
        return tempsReponseMs;
    }

    public int pointsFinaux() {
        return pointsFinaux;
    }

    public StatutCorrection statut() {
        return statut;
    }

    public Long idCorrection() {
        return idCorrection;
    }

    /** Sans le texte, qui est une réponse d'étudiant. */
    @Override
    public String toString() {
        return "ReponseACorriger[idReponse=" + idReponse + ", statut=" + statut + ", pointsFinaux=" + pointsFinaux + "]";
    }
}

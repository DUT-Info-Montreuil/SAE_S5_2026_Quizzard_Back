package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.QuestionParametree;
import fr.iutmontreuil.quizzard.features.quiz.domain.Bareme;

/** Conversion du résultat de l'UC13 en réponse JSON. */
final class BaremeMapper {

    private BaremeMapper() {
    }

    /**
     * {@code pointsMinimumJuste} vient de la formule du barème (réponse juste à la dernière milliseconde) : pointsMax
     * / 2 avec décroissance, pointsMax sans. L'aperçu de E3 l'affiche sans refaire le calcul.
     */
    static BaremeResponse versReponse(QuestionParametree q) {
        Bareme bareme = q.bareme();
        long dureeMs = q.dureeEffectiveSec() * 1000L;
        return new BaremeResponse(q.idQuestion(), bareme.pointsMax(), bareme.decroissanceTemps(),
                bareme.pointsPartiels(), q.dureeSec(), q.dureeEffectiveSec(),
                bareme.calculerPoints(dureeMs, dureeMs, 1), q.modifiable());
    }
}

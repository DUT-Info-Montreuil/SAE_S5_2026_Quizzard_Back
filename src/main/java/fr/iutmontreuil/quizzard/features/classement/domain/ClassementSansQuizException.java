package fr.iutmontreuil.quizzard.features.classement.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Aucun quiz relié : 422 {@code CLASSEMENT_SANS_QUIZ}, sur le champ {@code idQuiz}. Un classement relie au moins un
 * quiz (cahier des charges §3.3.1.4) ; le « classement vide » d'E4 n'existe que côté front, avant l'enregistrement.
 */
public class ClassementSansQuizException extends ExceptionDonneesInvalides {

    public static final String CODE = "CLASSEMENT_SANS_QUIZ";

    public ClassementSansQuizException() {
        super("idQuiz", "Cochez au moins un quiz.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

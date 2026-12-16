package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.domain.EcranSaisi;

/**
 * Données de la configuration du déroulé (UC14). L'enseignant vient de la session de connexion, jamais de la
 * requête.
 *
 * @param delaiPassageAutoSec délai du passage automatique, {@code null} en passage manuel
 * @param affichageCours      {@code PROJETE_SEUL} ou {@code AUSSI_ETUDIANTS}, contrôlé par le domaine
 * @param ecransParQuestion   écrans des questions modifiées, dans l'ordre de la requête ; les autres questions gardent
 *                            les leurs
 */
public record ConfigurerDerouleDto(Long idQuiz, Long idEnseignant, boolean estNote, boolean passageAutomatique,
                                   Integer delaiPassageAutoSec, String affichageCours,
                                   List<EcransQuestion> ecransParQuestion) {

    public ConfigurerDerouleDto {
        ecransParQuestion = ecransParQuestion == null ? List.of() : List.copyOf(ecransParQuestion);
    }

    /** Écrans saisis pour une question ; {@code ecrans} vide retire tous ses écrans. */
    public record EcransQuestion(Long idQuestion, List<EcranSaisi> ecrans) {
    }
}

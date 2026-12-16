package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code PUT /api/quiz/{idQuiz}/deroule} (UC14). Un champ obligatoire absent, un élément de liste nul, une
 * liste trop longue ou une valeur du mauvais type donnent 400 ; les bornes, l'affichage, les types d'écran, les rangs,
 * les délais et les paramètres sont des règles métier, contrôlées par le domaine (422).
 *
 * @param delaiPassageAutoSec entier de 3 à 60 en passage automatique, absent ou {@code null} en manuel
 * @param affichageCours      {@code PROJETE_SEUL} ou {@code AUSSI_ETUDIANTS}
 * @param ecransParQuestion   écrans des questions modifiées (50 au plus) ; absent : aucune question ne change
 */
record ConfigurerDerouleRequete(
        @NotNull(message = "Le mode du quiz est obligatoire.") Boolean estNote,
        @NotNull(message = "Le passage à la question suivante est obligatoire.") Boolean passageAutomatique,
        Integer delaiPassageAutoSec,
        @NotNull(message = "L'affichage du cours est obligatoire.") String affichageCours,
        @Size(max = 50, message = "50 questions au plus par enregistrement.")
        List<@NotNull(message = "Les écrans d'une question ne peuvent pas être vides.") @Valid
                EcransQuestionRequete> ecransParQuestion) {

    /** Écrans d'une question ; une liste vide retire tous ses écrans. */
    record EcransQuestionRequete(
            @NotNull(message = "La question est obligatoire.") Long idQuestion,
            @NotNull(message = "La liste des écrans est obligatoire.")
            List<@NotNull(message = "Un écran ne peut pas être vide.") @Valid EcranRequete> ecrans) {
    }

    /**
     * @param parametres réglages propres au type, absents pour les valeurs par défaut : {@code nbLignes} (classement),
     *                   {@code afficherPourcentages} (répartition)
     */
    record EcranRequete(
            @NotNull(message = "Le type d'écran est obligatoire.") String typeEcran,
            @NotNull(message = "Le rang de l'écran est obligatoire.") Integer rang,
            @NotNull(message = "Le délai après la clôture est obligatoire.") Integer delaiApresClotureSec,
            Map<String, Object> parametres) {
    }
}

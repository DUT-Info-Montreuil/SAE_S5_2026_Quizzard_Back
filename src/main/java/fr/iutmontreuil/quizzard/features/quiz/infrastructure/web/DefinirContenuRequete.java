package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Corps de {@code PUT /api/questions/{idQuestion}/contenu} (UC4). Un type absent ou inconnu, un élément de liste nul
 * ou une valeur du mauvais type donnent 400 ; les bornes, longueurs, doublons et la cohérence entre le type et la
 * liste sont des règles métier, contrôlées par le domaine (422).
 *
 * @param enonce       texte de 1 000 caractères au plus ; vide accepté pour un brouillon
 * @param propositions liste d'un QCM, dans l'ordre d'affichage ; absente ou vide pour un autre type
 * @param paires       liste d'une question « points à relier » ; absente ou vide pour un autre type
 * @param motifs       liste d'une réponse libre ; absente ou vide pour un autre type
 * @param idImage      image téléversée à rattacher, ou {@code null} pour retirer l'image
 */
record DefinirContenuRequete(
        @NotNull(message = "Le type de question est obligatoire.") TypeQuestion type,
        String enonce,
        List<@NotNull(message = "Une proposition ne peut pas être vide.") @Valid PropositionRequete> propositions,
        List<@NotNull(message = "Une paire ne peut pas être vide.") @Valid PaireRequete> paires,
        List<@NotNull(message = "Un motif ne peut pas être vide.") @Valid MotifRequete> motifs,
        Long idImage) {

    record PropositionRequete(
            String libelle,
            @NotNull(message = "Indiquez si la proposition est une bonne réponse.") Boolean estCorrecte,
            Long idImage) {
    }

    record PaireRequete(String elementGauche, String elementDroit, Long idImageGauche, Long idImageDroite) {
    }

    record MotifRequete(
            String motif,
            @NotNull(message = "Le mode du motif est obligatoire.") ModeMotif modeMotif) {
    }
}

package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/classements} et de {@code PUT /api/classements/{idClassement}} (UC10). Un identifiant
 * de quiz nul ou plus de 200 quiz donnent 400 REQUETE_INVALIDE ; un nom absent ou vide et une liste absente ou vide
 * sont des règles métier (422, codes {@code NOM_CLASSEMENT_INVALIDE} et {@code CLASSEMENT_SANS_QUIZ}).
 *
 * @param idQuiz quiz reliés (les doublons sont ignorés)
 */
record EnregistrerClassementRequete(
        String nom,
        @Size(max = 200, message = "200 quiz au plus.")
        List<@NotNull(message = "Un identifiant de quiz est vide.") Long> idQuiz) {
}

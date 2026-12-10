package fr.iutmontreuil.quizzard.shared.infrastructure.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

/**
 * Lecture stricte des nombres entiers dans le JSON reçu (QUIZZARD-73) : par défaut, Jackson accepte {@code 1.5}
 * (tronqué en 1) et {@code "1"} pour un champ entier. Un décimal ou un texte y est désormais refusé : 400
 * REQUETE_INVALIDE « Certaines valeurs sont invalides. » (QUIZZARD-140), pour toutes les routes (position d'une page,
 * barème, réponse d'un étudiant…).
 */
@Configuration
class JsonConfig {

    @Bean
    JsonMapperBuilderCustomizer entiersStricts() {
        return constructeur -> constructeur.withCoercionConfig(LogicalType.Integer, regles -> regles
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.String, CoercionAction.Fail));
    }
}

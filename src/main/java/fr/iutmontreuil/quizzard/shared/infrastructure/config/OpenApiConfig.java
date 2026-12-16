package fr.iutmontreuil.quizzard.shared.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/**
 * Documentation OpenAPI générée depuis les contrôleurs (springdoc) : schéma sur {@code /v3/api-docs}, Swagger UI sur
 * {@code /swagger-ui.html}, servie par l'application elle-même (aucun CDN).
 * <p>
 * Ces routes ne sont pas publiques : {@code SecurityConfig} les laisse sous « tout compte connecté ». En développement,
 * {@code SECURITE_OUVERTE=true} les ouvre comme le reste.
 */
@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI documentationApi() {
        return new OpenAPI().info(new Info()
                .title("API Quizzard")
                .version("v1")
                .description("""
                        Back-end de Quizzard (SAÉ 5.01A, IUT de Montreuil).

                        - **Enseignant** : routes `/api/**`, session HTTP (cookie) et jeton CSRF dans `X-XSRF-TOKEN` \
                        pour les requêtes qui modifient des données.
                        - **Étudiant** : routes `/api/public/**`, jeton de participant dans l'en-tête \
                        `X-Jeton-Participant` (reçu en rejoignant une séance).
                        - **Temps réel** : WebSocket/STOMP sur `/ws`, non décrit ici (voir `docs/API.md` §4).

                        Format d'erreur commun : `{ "error", "request_id", "champs" }`."""));
    }
}

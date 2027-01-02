package fr.iutmontreuil.quizzard.shared.infrastructure.securite;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import fr.iutmontreuil.quizzard.shared.infrastructure.journalisation.ChampsJournal;

/**
 * Chaîne Spring Security du socle : refus par défaut, seules les routes listées ici sont publiques.
 * Ordre des middlewares : journalisation (hors chaîne, en premier), puis cette chaîne.
 * <p>
 * La connexion, la déconnexion et le profil ({@code /api/auth/**}) sont dans la feature {@code compte} (UC1), qui ouvre
 * la session HTTP relue par cette chaîne.
 * <p>
 * Contrôle de rôle (QUIZZARD-152) : {@code /api/admin/**} exige le rôle administrateur, les autres routes
 * {@code /api} non publiques le rôle enseignant ; un compte connecté sans le bon rôle reçoit 403. Le rôle enregistré
 * en base est vérifié une seconde fois par {@link EnseignantConnecteSecurite}, ce qui couvre aussi
 * {@code SECURITE_OUVERTE}.
 * <p>
 * Interrupteur de développement {@code SECURITE_OUVERTE=true} (fichier .env) : ouvre toutes les routes et
 * coupe le CSRF, pour appeler l'API depuis Postman ou avec les profils de démonstration. Fermé par défaut. À supprimer
 * avec ces profils, maintenant que la connexion existe (TODO.md).
 * <p>
 * Routes des étudiants sans compte ({@code /api/public/**}) : ouvertes et hors CSRF, car elles ne reposent pas sur
 * un cookie de session. Le contrôle d'accès se fait par le jeton de participant (en-tête
 * {@code X-Jeton-Participant}), vérifié dans le cas d'usage de chaque route.
 */
@Configuration
class SecurityConfig {

    private static final Logger journal = LoggerFactory.getLogger(SecurityConfig.class);

    /** Routes des étudiants sans compte : protégées par le jeton de participant, pas par la session. */
    static final String ROUTES_PUBLIQUES = "/api/public/**";
    /** Routes de l'administrateur (UC19, UC20) : rôle {@code ADMINISTRATEUR} seulement. */
    static final String ROUTES_ADMINISTRATION = "/api/admin/**";
    /** Profil et déconnexion : tout compte connecté, quel que soit son rôle. */
    static final String ROUTES_COMPTE = "/api/auth/**";
    /** Connexion (UC1) : ouverte à un visiteur, avec un jeton CSRF. */
    static final String ROUTE_CONNEXION = "/api/auth/connexion";
    /** Jeton CSRF, demandé par le front avant la connexion. */
    static final String ROUTE_CSRF = "/api/auth/csrf";
    /** Toute autre route de l'API : espace enseignant, rôle {@code ENSEIGNANT} seulement. */
    static final String ROUTES_API = "/api/**";

    /**
     * Rôles de la colonne {@code enseignant.role}. La feature {@code compte} les donne à la session sous la forme
     * des autorités Spring {@code ROLE_ENSEIGNANT} et {@code ROLE_ADMINISTRATEUR}.
     */
    static final String ROLE_ENSEIGNANT = "ENSEIGNANT";
    static final String ROLE_ADMINISTRATEUR = "ADMINISTRATEUR";

    @Bean
    SecurityFilterChain chaineSecurite(HttpSecurity http, ReponsesRefusAcces refus, CsrfTokenRepository jetonsCsrf,
                                       @Value("${quizzard.securite.ouverte}") boolean ouverte) throws Exception {
        if (ouverte) {
            journal.warn("securite_ouverte : toutes les routes sont accessibles sans connexion (développement uniquement)");
            http.csrf(AbstractHttpConfigurer::disable);
        } else {
            http.csrf(csrf -> csrf.csrfTokenRepository(jetonsCsrf).ignoringRequestMatchers(ROUTES_PUBLIQUES));
        }
        http
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(routes -> {
                    routes.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                            .requestMatchers("/error").permitAll()
                            .requestMatchers(ROUTES_PUBLIQUES).permitAll()
                            .requestMatchers(HttpMethod.GET, ROUTE_CSRF).permitAll()
                            .requestMatchers(HttpMethod.POST, ROUTE_CONNEXION).permitAll()
                            // Poignée de main WebSocket : l'accès est contrôlé dans la trame STOMP CONNECT.
                            .requestMatchers("/ws", "/ws/**").permitAll();
                    if (ouverte) {
                        routes.anyRequest().permitAll();
                    } else {
                        // Rôle exigé par route (QUIZZARD-152) : un rôle non autorisé reçoit 403, pas 404.
                        routes.requestMatchers(ROUTES_ADMINISTRATION).hasRole(ROLE_ADMINISTRATEUR)
                                .requestMatchers(ROUTES_COMPTE).authenticated()
                                .requestMatchers(ROUTES_API).hasRole(ROLE_ENSEIGNANT)
                                .anyRequest().authenticated();
                    }
                })
                .exceptionHandling(erreurs -> erreurs
                        .authenticationEntryPoint(refus)
                        .accessDeniedHandler(refus))
                // API REST consommée par le front React : pas de page de connexion ni de fenêtre Basic.
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /** Jeton CSRF gardé dans la session, attendu dans l'en-tête que le front envoie (docs/API.md §1). */
    @Bean
    CsrfTokenRepository jetonsCsrf() {
        HttpSessionCsrfTokenRepository jetons = new HttpSessionCsrfTokenRepository();
        jetons.setHeaderName("X-XSRF-TOKEN");
        return jetons;
    }

    /** CORS : seul le front React (FRONT_URL) peut appeler l'API depuis un navigateur, cookies compris. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${quizzard.front.url}") String urlFront) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(urlFront));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("*"));
        // Date : heure du serveur, lue par le front pour caler le décompte d'une question (docs/API.md §4).
        // Content-Disposition : nom du fichier de l'export CSV (UC18).
        cors.setExposedHeaders(List.of(ChampsJournal.EN_TETE_REQUEST_ID, HttpHeaders.DATE,
                HttpHeaders.CONTENT_DISPOSITION));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}

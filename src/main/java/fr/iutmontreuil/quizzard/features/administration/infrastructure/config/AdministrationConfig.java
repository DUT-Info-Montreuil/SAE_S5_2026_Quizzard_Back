package fr.iutmontreuil.quizzard.features.administration.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import fr.iutmontreuil.quizzard.features.administration.domain.SeuilAlerte;

/** Seuil d'alerte du disque ({@code STOCKAGE_SEUIL_ALERTE}) : une valeur hors de 1 à 100 empêche le démarrage. */
@Configuration
class AdministrationConfig {

    @Bean
    SeuilAlerte seuilAlerte(@Value("${quizzard.stockage.seuil-alerte}") int pourcentage) {
        return new SeuilAlerte(pourcentage);
    }
}

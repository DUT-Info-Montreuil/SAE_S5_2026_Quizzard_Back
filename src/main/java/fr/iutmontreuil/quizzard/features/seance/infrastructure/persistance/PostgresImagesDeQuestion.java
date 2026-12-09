package fr.iutmontreuil.quizzard.features.seance.infrastructure.persistance;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;

/**
 * Image d'une question, par une requête SQL propre à la feature {@code seance} : elle ne passe pas par
 * l'infrastructure de la feature {@code quiz}.
 */
@Repository
class PostgresImagesDeQuestion implements ImagesDeQuestion {

    private final JdbcClient jdbc;

    PostgresImagesDeQuestion(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ImageDeQuestion> trouver(Long idQuestion) {
        return jdbc.sql("""
                        SELECT largeur, hauteur, chemin_stockage, type_mime FROM image
                         WHERE id_question = :idQuestion AND chemin_stockage IS NOT NULL
                        """)
                .param("idQuestion", idQuestion)
                .query((l, i) -> new ImageDeQuestion(l.getInt("largeur"), l.getInt("hauteur"),
                        l.getString("chemin_stockage"), l.getString("type_mime")))
                .optional();
    }
}

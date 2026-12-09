package fr.iutmontreuil.quizzard.features.seance.infrastructure.persistance;

import java.util.LinkedHashMap;
import java.util.Map;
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

    @Override
    public Optional<ImageDeQuestion> trouverPourProposition(Long idQuestion, Long idProposition) {
        return jdbc.sql("""
                        SELECT i.largeur, i.hauteur, i.chemin_stockage, i.type_mime
                          FROM proposition p
                          JOIN image i ON i.id_image = p.id_image
                         WHERE p.id_question = :idQuestion AND p.id_proposition = :idProposition
                           AND i.chemin_stockage IS NOT NULL
                        """)
                .param("idQuestion", idQuestion)
                .param("idProposition", idProposition)
                .query((l, i) -> new ImageDeQuestion(l.getInt("largeur"), l.getInt("hauteur"),
                        l.getString("chemin_stockage"), l.getString("type_mime")))
                .optional();
    }

    @Override
    public Map<Long, ImageDeQuestion> pourPropositions(Long idQuestion) {
        Map<Long, ImageDeQuestion> images = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT p.id_proposition, i.largeur, i.hauteur, i.chemin_stockage, i.type_mime
                          FROM proposition p
                          JOIN image i ON i.id_image = p.id_image
                         WHERE p.id_question = :idQuestion AND i.chemin_stockage IS NOT NULL
                        """)
                .param("idQuestion", idQuestion)
                .query((l, i) -> images.put(l.getLong("id_proposition"), new ImageDeQuestion(l.getInt("largeur"),
                        l.getInt("hauteur"), l.getString("chemin_stockage"), l.getString("type_mime"))))
                .list();
        return images;
    }
}

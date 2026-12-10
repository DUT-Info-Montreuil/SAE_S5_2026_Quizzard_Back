package fr.iutmontreuil.quizzard.features.seance.infrastructure.persistance;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.seance.application.dto.ImageDeQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion.Dimensions;
import fr.iutmontreuil.quizzard.features.seance.application.port.ImagesDeQuestion;

/**
 * Images d'une question et de ses réponses, par des requêtes SQL propres à la feature {@code seance} : elles ne
 * passent pas par l'infrastructure de la feature {@code quiz}.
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
                .query((l, i) -> imageDeQuestion(l))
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
                .query((l, i) -> imageDeQuestion(l))
                .optional();
    }

    @Override
    public Optional<ImageDeQuestion> trouverPourElement(Long idQuestion, Long idPaire, Cote cote) {
        // Nom de colonne choisi parmi deux valeurs fixes : rien ne vient de la requête HTTP.
        String colonne = cote == Cote.GAUCHE ? "id_image_gauche" : "id_image_droite";
        return jdbc.sql("""
                        SELECT i.largeur, i.hauteur, i.chemin_stockage, i.type_mime
                          FROM paire p
                          JOIN image i ON i.id_image = p.%s
                         WHERE p.id_question = :idQuestion AND p.id_paire = :idPaire
                           AND i.chemin_stockage IS NOT NULL
                        """.formatted(colonne))
                .param("idQuestion", idQuestion)
                .param("idPaire", idPaire)
                .query((l, i) -> imageDeQuestion(l))
                .optional();
    }

    /** Une seule requête : l'image de la question, celles des propositions et celles des éléments à relier. */
    @Override
    public ImagesQuestion dimensions(Long idQuestion) {
        Dimensions[] question = new Dimensions[1];
        Map<Long, Dimensions> propositions = new HashMap<>();
        Map<Long, Dimensions> gauches = new HashMap<>();
        Map<Long, Dimensions> droites = new HashMap<>();
        jdbc.sql("""
                        SELECT 'QUESTION' AS porteur, NULL::BIGINT AS id, largeur, hauteur FROM image
                         WHERE id_question = :idQuestion AND chemin_stockage IS NOT NULL
                        UNION ALL
                        SELECT 'PROPOSITION', p.id_proposition, i.largeur, i.hauteur
                          FROM proposition p JOIN image i ON i.id_image = p.id_image
                         WHERE p.id_question = :idQuestion AND i.chemin_stockage IS NOT NULL
                        UNION ALL
                        SELECT 'GAUCHE', p.id_paire, i.largeur, i.hauteur
                          FROM paire p JOIN image i ON i.id_image = p.id_image_gauche
                         WHERE p.id_question = :idQuestion AND i.chemin_stockage IS NOT NULL
                        UNION ALL
                        SELECT 'DROITE', p.id_paire, i.largeur, i.hauteur
                          FROM paire p JOIN image i ON i.id_image = p.id_image_droite
                         WHERE p.id_question = :idQuestion AND i.chemin_stockage IS NOT NULL
                        """)
                .param("idQuestion", idQuestion)
                .query(l -> {
                    Dimensions dimensions = new Dimensions(l.getInt("largeur"), l.getInt("hauteur"));
                    Long id = l.getObject("id", Long.class);
                    switch (l.getString("porteur")) {
                        case "PROPOSITION" -> propositions.put(id, dimensions);
                        case "GAUCHE" -> gauches.put(id, dimensions);
                        case "DROITE" -> droites.put(id, dimensions);
                        default -> question[0] = dimensions;
                    }
                });
        return new ImagesQuestion(question[0], propositions, gauches, droites);
    }

    private static ImageDeQuestion imageDeQuestion(java.sql.ResultSet l) throws java.sql.SQLException {
        return new ImageDeQuestion(l.getInt("largeur"), l.getInt("hauteur"), l.getString("chemin_stockage"),
                l.getString("type_mime"));
    }
}

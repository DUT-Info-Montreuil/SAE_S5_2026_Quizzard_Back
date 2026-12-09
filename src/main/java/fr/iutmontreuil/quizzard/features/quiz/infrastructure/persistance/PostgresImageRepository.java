package fr.iutmontreuil.quizzard.features.quiz.infrastructure.persistance;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.application.port.ImageRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;

/** Images des questions (UC4), en SQL, dans la table {@code image}. */
@Repository
class PostgresImageRepository implements ImageRepository {

    private final JdbcClient jdbc;

    PostgresImageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Image> trouverPourRattachement(Long idImage, Long idEnseignant) {
        return jdbc.sql("""
                        SELECT i.id_image, i.id_enseignant, i.nom_fichier, i.chemin_stockage, i.type_mime,
                               i.taille_octets, i.largeur, i.hauteur, i.empreinte, i.date_ajout,
                               COALESCE(i.id_question,
                                        (SELECT p.id_question FROM proposition p WHERE p.id_image = i.id_image),
                                        (SELECT pa.id_question FROM paire pa
                                          WHERE pa.id_image_gauche = i.id_image OR pa.id_image_droite = i.id_image
                                          LIMIT 1))
                                   AS id_question
                          FROM image i
                         WHERE i.id_image = :idImage AND i.id_enseignant = :idEnseignant
                           AND i.chemin_stockage IS NOT NULL
                        """)
                .param("idImage", idImage)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new Image(l.getLong("id_image"), l.getLong("id_enseignant"),
                        l.getObject("id_question", Long.class), l.getString("nom_fichier"),
                        l.getString("chemin_stockage"), l.getString("type_mime"), l.getLong("taille_octets"),
                        l.getInt("largeur"), l.getInt("hauteur"), l.getString("empreinte"),
                        l.getTimestamp("date_ajout").toLocalDateTime()))
                .optional();
    }

    @Override
    public Image enregistrer(Image image) {
        Long idImage = jdbc.sql("""
                        INSERT INTO image (nom_fichier, chemin_stockage, type_mime, taille_octets, largeur, hauteur,
                                           empreinte, date_ajout, id_enseignant, id_question)
                        VALUES (:nomFichier, :chemin, :typeMime, :taille, :largeur, :hauteur, :empreinte, :dateAjout,
                                :idEnseignant, NULL)
                        RETURNING id_image
                        """)
                .param("nomFichier", image.nomFichier())
                .param("chemin", image.cheminStockage())
                .param("typeMime", image.typeMime())
                .param("taille", image.tailleOctets())
                .param("largeur", image.largeur())
                .param("hauteur", image.hauteur())
                .param("empreinte", image.empreinte())
                .param("dateAjout", image.dateAjout())
                .param("idEnseignant", image.idEnseignant())
                .query(Long.class)
                .single();
        return new Image(idImage, image.idEnseignant(), null, image.nomFichier(), image.cheminStockage(),
                image.typeMime(), image.tailleOctets(), image.largeur(), image.hauteur(), image.empreinte(),
                image.dateAjout());
    }
}

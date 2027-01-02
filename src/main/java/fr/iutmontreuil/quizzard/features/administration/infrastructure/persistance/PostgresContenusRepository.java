package fr.iutmontreuil.quizzard.features.administration.infrastructure.persistance;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.administration.application.port.ContenusRepository;
import fr.iutmontreuil.quizzard.features.administration.domain.Contenu;
import fr.iutmontreuil.quizzard.features.administration.domain.ImageLibre;
import fr.iutmontreuil.quizzard.features.administration.domain.TypeContenu;

/**
 * Espace occupé, lu en SQL dans les tables du cours, du quiz et de la séance sans passer par l'infrastructure de ces
 * features. Aucune écriture ; de {@code participant} et {@code reponse}, seule la taille de la table est lue.
 */
@Repository
class PostgresContenusRepository implements ContenusRepository {

    private final JdbcClient jdbc;
    private final Clock horloge;

    PostgresContenusRepository(JdbcClient jdbc, Clock horloge) {
        this.jdbc = jdbc;
        this.horloge = horloge;
    }

    /**
     * Une seule requête. Les questions archivées comptent : leurs images restent sur le disque. {@code UNION} retire
     * les doublons : une image n'est comptée qu'une fois par quiz.
     */
    @Override
    public List<Contenu> listerContenus() {
        return jdbc.sql("""
                        WITH usage_image AS (
                            SELECT id_question, id_image FROM image WHERE id_question IS NOT NULL
                            UNION SELECT id_question, id_image FROM proposition WHERE id_image IS NOT NULL
                            UNION SELECT id_question, id_image_gauche FROM paire WHERE id_image_gauche IS NOT NULL
                            UNION SELECT id_question, id_image_droite FROM paire WHERE id_image_droite IS NOT NULL
                        ), image_quiz AS (
                            SELECT DISTINCT q.id_quiz, i.id_image, i.taille_octets
                              FROM usage_image u
                              JOIN question q ON q.id_question = u.id_question
                              JOIN image i ON i.id_image = u.id_image
                             WHERE i.chemin_stockage IS NOT NULL
                        ), taille_quiz AS (
                            SELECT id_quiz, sum(taille_octets) AS taille FROM image_quiz GROUP BY id_quiz
                        ), seances_quiz AS (
                            SELECT id_quiz, count(*) AS nombre, max(date_cloture) AS derniere
                              FROM session_quiz WHERE etat = 'CLOTUREE' GROUP BY id_quiz
                        ), detail_quiz AS (
                            SELECT z.id_quiz, z.id_cours, z.titre, z.archive, COALESCE(t.taille, 0) AS taille,
                                   COALESCE(s.nombre, 0) AS nombre, s.derniere
                              FROM quiz z
                              LEFT JOIN taille_quiz t ON t.id_quiz = z.id_quiz
                              LEFT JOIN seances_quiz s ON s.id_quiz = z.id_quiz
                        ), total_quiz AS (
                            SELECT id_cours, sum(taille) AS taille, sum(nombre) AS nombre, max(derniere) AS derniere
                              FROM detail_quiz GROUP BY id_cours
                        ), total_version AS (
                            SELECT id_cours, max(numero) AS numero,
                                   COALESCE(sum(taille_octets) FILTER (WHERE chemin_stockage IS NOT NULL), 0) AS taille
                              FROM version_cours GROUP BY id_cours
                        ), contenu AS (
                            SELECT 'COURS' AS type, c.id_cours AS id, c.id_cours, c.titre, v.numero AS numero_version,
                                   COALESCE(v.taille, 0) + COALESCE(t.taille, 0) AS taille,
                                   COALESCE(t.nombre, 0) AS nombre_seances, t.derniere, c.archive
                              FROM cours c
                              LEFT JOIN total_version v ON v.id_cours = c.id_cours
                              LEFT JOIN total_quiz t ON t.id_cours = c.id_cours
                            UNION ALL
                            SELECT 'QUIZ', id_quiz, id_cours, titre, NULL, taille, nombre, derniere, archive
                              FROM detail_quiz
                        )
                        SELECT k.type, k.id, k.titre, k.numero_version, k.taille, k.nombre_seances, k.derniere,
                               k.archive, COALESCE(left(NULLIF(btrim(e.prenom), ''), 1) || '. ', '') || e.nom
                                   AS enseignant
                          FROM contenu k
                          JOIN cours c ON c.id_cours = k.id_cours
                          JOIN enseignant e ON e.id_enseignant = c.id_enseignant
                         ORDER BY k.taille DESC, k.titre, k.type, k.id
                        """)
                .query((l, i) -> new Contenu(TypeContenu.valueOf(l.getString("type")), l.getLong("id"),
                        l.getString("titre"), l.getObject("numero_version", Integer.class),
                        l.getString("enseignant"), l.getLong("taille"), l.getInt("nombre_seances"),
                        instant(l.getTimestamp("derniere")), l.getBoolean("archive")))
                .list();
    }

    @Override
    public Set<String> cheminsConnus() {
        return new HashSet<>(jdbc.sql("""
                        SELECT chemin_stockage FROM version_cours WHERE chemin_stockage IS NOT NULL
                        UNION ALL
                        SELECT chemin_stockage FROM image WHERE chemin_stockage IS NOT NULL
                        """)
                .query(String.class)
                .list());
    }

    @Override
    public List<ImageLibre> imagesSansQuestion() {
        return jdbc.sql("""
                        SELECT i.id_image, i.chemin_stockage, i.taille_octets, i.date_ajout
                          FROM image i
                         WHERE i.id_question IS NULL AND i.chemin_stockage IS NOT NULL
                           AND NOT EXISTS (SELECT 1 FROM proposition p WHERE p.id_image = i.id_image)
                           AND NOT EXISTS (SELECT 1 FROM paire p WHERE p.id_image_gauche = i.id_image)
                           AND NOT EXISTS (SELECT 1 FROM paire p WHERE p.id_image_droite = i.id_image)
                        """)
                .query((l, i) -> new ImageLibre(l.getLong("id_image"), l.getString("chemin_stockage"),
                        l.getLong("taille_octets"), instant(l.getTimestamp("date_ajout"))))
                .list();
    }

    /** Tables, index et textes longs compris, y compris la place pas encore rendue par PostgreSQL. */
    @Override
    public long tailleHistorique() {
        return jdbc.sql("""
                        SELECT sum(pg_total_relation_size(t::regclass))::BIGINT
                          FROM unnest(ARRAY['session_quiz', 'seance_question', 'participant', 'correction', 'reponse',
                                            'reponse_choix', 'reponse_lien']) AS t
                        """)
                .query(Long.class)
                .single();
    }

    private Instant instant(Timestamp date) {
        return date == null ? null : date.toLocalDateTime().atZone(horloge.getZone()).toInstant();
    }
}

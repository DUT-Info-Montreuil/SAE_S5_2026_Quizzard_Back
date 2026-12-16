package fr.iutmontreuil.quizzard.features.quiz.infrastructure.persistance;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuLu;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAEditerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuLibre;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuQcm;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion.ContenuRelier;
import fr.iutmontreuil.quizzard.features.quiz.domain.MotifSaisi;
import fr.iutmontreuil.quizzard.features.quiz.domain.PaireSaisie;
import fr.iutmontreuil.quizzard.features.quiz.domain.PropositionSaisie;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAEditer;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;

/**
 * Contenu d'une question (UC4), en SQL, dans les tables existantes : le type est une colonne de {@code question}, le
 * contenu va dans {@code proposition}, {@code paire} ou {@code motif}. La ligne du quiz est verrouillée avant de
 * chercher une séance en cours, comme pour le barème (UC13).
 */
@Repository
class PostgresQuestionAEditerRepository implements QuestionAEditerRepository {

    private final JdbcClient jdbc;

    PostgresQuestionAEditerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ligne de la question, avant de lire son contenu et de chercher une séance en cours. */
    private record Ligne(Long idQuestion, Long idQuiz, TypeQuestion type, String enonce, boolean verrouillee,
                         boolean pointsPartiels, Long idImage) {
    }

    private static final String SELECTION = """
            SELECT q.id_question, q.id_quiz, q.type, q.enonce, q.verrouillee, q.points_partiels,
                   (SELECT i.id_image FROM image i WHERE i.id_question = q.id_question) AS id_image
              FROM question q
              JOIN quiz z ON z.id_quiz = q.id_quiz
              JOIN cours c ON c.id_cours = z.id_cours
             WHERE q.id_question = :idQuestion
               AND c.id_enseignant = :idEnseignant
               AND NOT q.archivee AND NOT z.archive AND NOT c.archive
            """;

    @Override
    public Optional<QuestionAEditer> trouver(Long idQuestion, Long idEnseignant) {
        return chercher(SELECTION, idQuestion, idEnseignant);
    }

    @Override
    public Optional<QuestionAEditer> trouverPourModification(Long idQuestion, Long idEnseignant) {
        return chercher(SELECTION + " FOR UPDATE OF z", idQuestion, idEnseignant);
    }

    private Optional<QuestionAEditer> chercher(String sql, Long idQuestion, Long idEnseignant) {
        return jdbc.sql(sql)
                .param("idQuestion", idQuestion)
                .param("idEnseignant", idEnseignant)
                .query((l, i) -> new Ligne(l.getLong("id_question"), l.getLong("id_quiz"),
                        TypeQuestion.valueOf(l.getString("type")), l.getString("enonce"), l.getBoolean("verrouillee"),
                        l.getBoolean("points_partiels"), l.getObject("id_image", Long.class)))
                .optional()
                .map(l -> new QuestionAEditer(l.idQuestion(), l.idQuiz(), quizEnSeance(l.idQuiz()), l.verrouillee(),
                        contenu(l.idQuestion(), l.type(), l.enonce()), l.idImage(), l.pointsPartiels()));
    }

    /** Séance lancée et pas encore terminée : préparée (première question pas encore ouverte) ou en cours. */
    private boolean quizEnSeance(Long idQuiz) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_quiz WHERE id_quiz = :idQuiz AND etat <> 'CLOTUREE')")
                .param("idQuiz", idQuiz)
                .query(Boolean.class)
                .single();
    }

    /** Contenu enregistré, en valeurs : seule la liste du type est lue. */
    private ContenuQuestion contenu(Long idQuestion, TypeQuestion type, String enonce) {
        ContenuLu lu = lireLignes(idQuestion, type, enonce, false, null);
        return switch (type) {
            case QCM -> new ContenuQcm(enonce, lu.propositions().stream()
                    .map(p -> new PropositionSaisie(p.libelle(), p.estCorrecte(),
                            p.image() == null ? null : p.image().idImage())).toList());
            case POINTS_A_RELIER -> new ContenuRelier(enonce, lu.paires().stream()
                    .map(p -> new PaireSaisie(p.elementGauche(), p.elementDroit(), idImage(p.imageGauche()),
                            idImage(p.imageDroite()))).toList());
            case REPONSE_LIBRE -> new ContenuLibre(enonce, lu.motifs().stream()
                    .map(m -> new MotifSaisi(m.motif(), m.modeMotif())).toList());
        };
    }

    @Override
    public ContenuLu lire(Long idQuestion) {
        record Entete(TypeQuestion type, String enonce, boolean verrouillee) {
        }
        Entete entete = jdbc.sql("SELECT type, enonce, verrouillee FROM question WHERE id_question = :idQuestion")
                .param("idQuestion", idQuestion)
                .query((l, i) -> new Entete(TypeQuestion.valueOf(l.getString("type")), l.getString("enonce"),
                        l.getBoolean("verrouillee")))
                .single();
        ContenuLu.ImageLue image = jdbc.sql("""
                        SELECT id_image, largeur, hauteur FROM image
                         WHERE id_question = :idQuestion AND chemin_stockage IS NOT NULL
                        """)
                .param("idQuestion", idQuestion)
                .query((l, i) -> new ContenuLu.ImageLue(l.getLong("id_image"), l.getInt("largeur"),
                        l.getInt("hauteur")))
                .optional()
                .orElse(null);
        return lireLignes(idQuestion, entete.type(), entete.enonce(), entete.verrouillee(), image);
    }

    private static Long idImage(ContenuLu.ImageLue image) {
        return image == null ? null : image.idImage();
    }

    /** Image d'un élément à relier, lue dans les colonnes {@code id_<cote>}, {@code largeur_<cote>}… */
    private static ContenuLu.ImageLue imageLue(java.sql.ResultSet ligne, String cote) throws java.sql.SQLException {
        Long id = ligne.getObject("id_" + cote, Long.class);
        return id == null ? null
                : new ContenuLu.ImageLue(id, ligne.getInt("largeur_" + cote), ligne.getInt("hauteur_" + cote));
    }

    private ContenuLu lireLignes(Long idQuestion, TypeQuestion type, String enonce, boolean verrouillee,
                                 ContenuLu.ImageLue image) {
        List<ContenuLu.Proposition> propositions = type != TypeQuestion.QCM ? List.of() : jdbc.sql("""
                        SELECT p.id_proposition, p.libelle, p.est_correcte, p.rang, i.id_image, i.largeur, i.hauteur
                          FROM proposition p
                          LEFT JOIN image i ON i.id_image = p.id_image AND i.chemin_stockage IS NOT NULL
                         WHERE p.id_question = :idQuestion ORDER BY p.rang, p.id_proposition
                        """)
                .param("idQuestion", idQuestion)
                .query((l, i) -> new ContenuLu.Proposition(l.getLong("id_proposition"), l.getString("libelle"),
                        l.getBoolean("est_correcte"), l.getInt("rang"),
                        l.getObject("id_image", Long.class) == null ? null
                                : new ContenuLu.ImageLue(l.getLong("id_image"), l.getInt("largeur"),
                                        l.getInt("hauteur"))))
                .list();
        List<ContenuLu.Paire> paires = type != TypeQuestion.POINTS_A_RELIER ? List.of() : jdbc.sql("""
                        SELECT p.id_paire, p.element_gauche, p.element_droit,
                               g.id_image AS id_gauche, g.largeur AS largeur_gauche, g.hauteur AS hauteur_gauche,
                               d.id_image AS id_droite, d.largeur AS largeur_droite, d.hauteur AS hauteur_droite
                          FROM paire p
                          LEFT JOIN image g ON g.id_image = p.id_image_gauche AND g.chemin_stockage IS NOT NULL
                          LEFT JOIN image d ON d.id_image = p.id_image_droite AND d.chemin_stockage IS NOT NULL
                         WHERE p.id_question = :idQuestion ORDER BY p.id_paire
                        """)
                .param("idQuestion", idQuestion)
                .query((l, i) -> new ContenuLu.Paire(l.getLong("id_paire"), l.getString("element_gauche"),
                        l.getString("element_droit"), imageLue(l, "gauche"), imageLue(l, "droite")))
                .list();
        List<ContenuLu.Motif> motifs = type != TypeQuestion.REPONSE_LIBRE ? List.of() : jdbc.sql("""
                        SELECT id_motif, motif, mode_motif FROM motif
                         WHERE id_question = :idQuestion ORDER BY id_motif
                        """)
                .param("idQuestion", idQuestion)
                .query((l, i) -> new ContenuLu.Motif(l.getLong("id_motif"), l.getString("motif"),
                        ModeMotif.valueOf(l.getString("mode_motif"))))
                .list();
        return new ContenuLu(idQuestion, type, enonce, verrouillee, propositions, paires, motifs, image);
    }

    @Override
    public void enregistrerContenu(QuestionAEditer question) {
        Long idQuestion = question.idQuestion();
        jdbc.sql("""
                        UPDATE question SET type = :type, enonce = :enonce, points_partiels = :partiels
                         WHERE id_question = :idQuestion
                        """)
                .param("type", question.contenu().type().name())
                .param("enonce", question.contenu().enonce())
                .param("partiels", question.pointsPartiels())
                .param("idQuestion", idQuestion)
                .update();
        for (String table : List.of("proposition", "paire", "motif")) {
            jdbc.sql("DELETE FROM " + table + " WHERE id_question = :idQuestion")
                    .param("idQuestion", idQuestion)
                    .update();
        }
        insererContenu(idQuestion, question.contenu());

        // L'ancienne image redevient orpheline avant que la nouvelle soit rattachée : une image par question.
        if (question.idImage() == null) {
            jdbc.sql("UPDATE image SET id_question = NULL WHERE id_question = :idQuestion")
                    .param("idQuestion", idQuestion)
                    .update();
        } else {
            jdbc.sql("UPDATE image SET id_question = NULL WHERE id_question = :idQuestion AND id_image <> :idImage")
                    .param("idQuestion", idQuestion)
                    .param("idImage", question.idImage())
                    .update();
            rattacherImage(question.idImage(), idQuestion);
        }
    }

    @Override
    public Long enregistrerCopie(QuestionAEditer ancienne, QuestionAEditer copie) {
        Long idAncienne = ancienne.idQuestion();
        Long idCopie = jdbc.sql("""
                        INSERT INTO question (type, enonce, duree_sec, points_max, decroissance_temps, points_partiels,
                                              verrouillee, archivee, id_quiz)
                        SELECT :type, :enonce, duree_sec, points_max, decroissance_temps, :partiels, FALSE, FALSE,
                               id_quiz
                          FROM question WHERE id_question = :idAncienne
                        RETURNING id_question
                        """)
                .param("type", copie.contenu().type().name())
                .param("enonce", copie.contenu().enonce())
                .param("partiels", copie.pointsPartiels())
                .param("idAncienne", idAncienne)
                .query(Long.class)
                .single();
        insererContenu(idCopie, copie.contenu());
        jdbc.sql("""
                        INSERT INTO ecran_intermediaire (type_ecran, rang, delai_apres_cloture_sec, parametres,
                                                         id_question)
                        SELECT type_ecran, rang, delai_apres_cloture_sec, parametres, :idCopie
                          FROM ecran_intermediaire WHERE id_question = :idAncienne ORDER BY rang, id_ecran
                        """)
                .param("idCopie", idCopie)
                .param("idAncienne", idAncienne)
                .update();
        if (copie.idImage() != null) {
            rattacherImage(copie.idImage(), idCopie);
        }
        jdbc.sql("UPDATE question SET archivee = TRUE WHERE id_question = :idAncienne")
                .param("idAncienne", idAncienne)
                .update();
        // Seule la dernière version du cours présente la copie : les versions passées gardent la question jouée.
        jdbc.sql("""
                        UPDATE page_inseree SET id_question = :idCopie
                         WHERE id_question = :idAncienne
                           AND id_version = (SELECT v.id_version FROM version_cours v
                                               JOIN quiz z ON z.id_cours = v.id_cours
                                              WHERE z.id_quiz = :idQuiz
                                              ORDER BY v.numero DESC LIMIT 1)
                        """)
                .param("idCopie", idCopie)
                .param("idAncienne", idAncienne)
                .param("idQuiz", ancienne.idQuiz())
                .update();
        return idCopie;
    }

    private void rattacherImage(Long idImage, Long idQuestion) {
        jdbc.sql("UPDATE image SET id_question = :idQuestion WHERE id_image = :idImage")
                .param("idQuestion", idQuestion)
                .param("idImage", idImage)
                .update();
    }

    private void insererContenu(Long idQuestion, ContenuQuestion contenu) {
        switch (contenu) {
            case ContenuQcm qcm -> {
                for (int i = 0; i < qcm.propositions().size(); i++) {
                    PropositionSaisie p = qcm.propositions().get(i);
                    jdbc.sql("""
                                    INSERT INTO proposition (libelle, est_correcte, rang, id_question, id_image)
                                    VALUES (:libelle, :estCorrecte, :rang, :idQuestion, :idImage)
                                    """)
                            .param("libelle", p.libelle())
                            .param("idImage", p.idImage())
                            .param("estCorrecte", p.estCorrecte())
                            .param("rang", i + 1)
                            .param("idQuestion", idQuestion)
                            .update();
                }
            }
            case ContenuRelier relier -> {
                for (PaireSaisie p : relier.paires()) {
                    jdbc.sql("""
                                    INSERT INTO paire (element_gauche, element_droit, id_question, id_image_gauche,
                                                       id_image_droite)
                                    VALUES (:gauche, :droit, :idQuestion, :imageGauche, :imageDroite)
                                    """)
                            .param("gauche", p.elementGauche())
                            .param("droit", p.elementDroit())
                            .param("imageGauche", p.idImageGauche())
                            .param("imageDroite", p.idImageDroite())
                            .param("idQuestion", idQuestion)
                            .update();
                }
            }
            case ContenuLibre libre -> {
                for (MotifSaisi m : libre.motifs()) {
                    jdbc.sql("""
                                    INSERT INTO motif (motif, mode_motif, id_question)
                                    VALUES (:motif, :mode, :idQuestion)
                                    """)
                            .param("motif", m.motif())
                            .param("mode", m.modeMotif().name())
                            .param("idQuestion", idQuestion)
                            .update();
                }
            }
        }
    }
}

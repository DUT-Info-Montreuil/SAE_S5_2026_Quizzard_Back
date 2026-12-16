package fr.iutmontreuil.quizzard.features.quiz.infrastructure.persistance;

import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.quiz.application.port.QuizAConfigurerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.AffichageCours;
import fr.iutmontreuil.quizzard.features.quiz.domain.Deroule;
import fr.iutmontreuil.quizzard.features.quiz.domain.EcranIntermediaire;
import fr.iutmontreuil.quizzard.features.quiz.domain.PassageQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAConfigurer;
import fr.iutmontreuil.quizzard.features.quiz.domain.SequenceEcrans;
import fr.iutmontreuil.quizzard.features.quiz.domain.TypeEcran;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Déroulé d'un quiz et écrans intermédiaires de ses questions (UC14), en SQL. Comme pour le barème (UC13), la ligne
 * du quiz est verrouillée avant de chercher une séance non terminée : la recherche, faite par une requête suivante,
 * voit toute séance validée avant l'obtention du verrou, et un lancement (UC7, même verrou) attend la fin de
 * l'enregistrement.
 */
@Repository
class PostgresQuizAConfigurerRepository implements QuizAConfigurerRepository {

    private static final TypeReference<Map<String, Object>> OBJET_JSON = new TypeReference<>() {
    };

    private static final String SELECTION = """
            SELECT z.id_quiz, z.est_note, z.passage_automatique, z.delai_passage_auto_sec, z.affichage_cours
              FROM quiz z
              JOIN cours c ON c.id_cours = z.id_cours
             WHERE z.id_quiz = :idQuiz
               AND c.id_enseignant = :idEnseignant
               AND NOT z.archive AND NOT c.archive
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    PostgresQuizAConfigurerRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<QuizAConfigurer> trouver(Long idQuiz, Long idEnseignant) {
        return chercher(SELECTION, idQuiz, idEnseignant);
    }

    @Override
    public Optional<QuizAConfigurer> trouverPourModification(Long idQuiz, Long idEnseignant) {
        return chercher(SELECTION + " FOR UPDATE OF z", idQuiz, idEnseignant);
    }

    private Optional<QuizAConfigurer> chercher(String sql, Long idQuiz, Long idEnseignant) {
        return jdbc.sql(sql)
                .param("idQuiz", idQuiz)
                .param("idEnseignant", idEnseignant)
                // Valeurs déjà enregistrées : lues sans contrôle, comme le barème.
                .query((l, i) -> new Deroule(l.getBoolean("est_note"),
                        new PassageQuestion(l.getBoolean("passage_automatique"),
                                l.getObject("delai_passage_auto_sec", Integer.class)),
                        AffichageCours.valueOf(l.getString("affichage_cours"))))
                .optional()
                .map(deroule -> new QuizAConfigurer(idQuiz, quizEnSeance(idQuiz), deroule, sequences(idQuiz)));
    }

    /** Séance lancée et pas encore terminée : préparée (première question pas encore ouverte) ou en cours. */
    private boolean quizEnSeance(Long idQuiz) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM session_quiz WHERE id_quiz = :idQuiz AND etat <> 'CLOTUREE')")
                .param("idQuiz", idQuiz)
                .query(Boolean.class)
                .single();
    }

    /** Écrans de chaque question non archivée du quiz ; une question sans écran a une séquence vide. */
    private Map<Long, SequenceEcrans> sequences(Long idQuiz) {
        Map<Long, List<EcranIntermediaire>> ecrans = new LinkedHashMap<>();
        jdbc.sql("SELECT id_question FROM question WHERE id_quiz = :idQuiz AND NOT archivee ORDER BY id_question")
                .param("idQuiz", idQuiz)
                .query(Long.class)
                .list()
                .forEach(idQuestion -> ecrans.put(idQuestion, new ArrayList<>()));
        jdbc.sql("""
                        SELECT e.id_question, e.type_ecran, e.rang, e.delai_apres_cloture_sec,
                               e.parametres::text AS parametres
                          FROM ecran_intermediaire e
                          JOIN question q ON q.id_question = e.id_question
                         WHERE q.id_quiz = :idQuiz AND NOT q.archivee
                         ORDER BY e.id_question, e.rang, e.id_ecran
                        """)
                .param("idQuiz", idQuiz)
                .query((ResultSet l) -> {
                    ecrans.get(l.getLong("id_question")).add(new EcranIntermediaire(
                            TypeEcran.valueOf(l.getString("type_ecran")), l.getInt("rang"),
                            l.getInt("delai_apres_cloture_sec"), lire(l.getString("parametres"))));
                });
        Map<Long, SequenceEcrans> sequences = new LinkedHashMap<>();
        ecrans.forEach((idQuestion, liste) -> sequences.put(idQuestion, new SequenceEcrans(liste)));
        return sequences;
    }

    /** Paramètres enregistrés ; une valeur vide ou illisible (ligne antérieure à l'UC14) vaut « aucun ». */
    private Map<String, Object> lire(String parametres) {
        if (parametres == null) {
            return Map.of();
        }
        try {
            Map<String, Object> lus = json.readValue(parametres, OBJET_JSON);
            return lus == null ? Map.of() : lus;
        } catch (JacksonException e) {
            return Map.of();
        }
    }

    @Override
    public void enregistrerDeroule(QuizAConfigurer quiz) {
        Deroule deroule = quiz.deroule();
        jdbc.sql("""
                        UPDATE quiz
                           SET est_note = :estNote, passage_automatique = :passageAutomatique,
                               delai_passage_auto_sec = :delai, affichage_cours = :affichage
                         WHERE id_quiz = :idQuiz
                        """)
                .param("estNote", deroule.estNote())
                .param("passageAutomatique", deroule.passage().automatique())
                .param("delai", deroule.passage().delaiSec(), Types.INTEGER)
                .param("affichage", deroule.affichageCours().name())
                .param("idQuiz", quiz.idQuiz())
                .update();
        quiz.sequencesModifiees().forEach((idQuestion, sequence) -> {
            jdbc.sql("DELETE FROM ecran_intermediaire WHERE id_question = :idQuestion")
                    .param("idQuestion", idQuestion)
                    .update();
            for (EcranIntermediaire ecran : sequence.ecrans()) {
                jdbc.sql("""
                                INSERT INTO ecran_intermediaire (type_ecran, rang, delai_apres_cloture_sec,
                                                                 parametres, id_question)
                                VALUES (:type, :rang, :delai, CAST(:parametres AS jsonb), :idQuestion)
                                """)
                        .param("type", ecran.type().name())
                        .param("rang", ecran.rang())
                        .param("delai", ecran.delaiApresClotureSec())
                        .param("parametres", json.writeValueAsString(ecran.parametres()))
                        .param("idQuestion", idQuestion)
                        .update();
            }
        });
    }
}

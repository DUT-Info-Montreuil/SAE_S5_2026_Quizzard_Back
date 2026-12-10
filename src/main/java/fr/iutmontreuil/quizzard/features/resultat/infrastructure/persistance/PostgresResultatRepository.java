package fr.iutmontreuil.quizzard.features.resultat.infrastructure.persistance;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.resultat.application.port.ResultatRepository;
import fr.iutmontreuil.quizzard.features.resultat.domain.ImageReponse;
import fr.iutmontreuil.quizzard.features.resultat.domain.ParticipantSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionSeance.PropositionSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.ReponseSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceConsultee;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceResumee;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/**
 * Historique et résultats des séances (UC17), lus en SQL dans les tables du cours et de la séance : la feature
 * {@code resultat} n'importe jamais l'infrastructure des features {@code cours} et {@code seance}. Aucune écriture.
 */
@Repository
class PostgresResultatRepository implements ResultatRepository {

    private final JdbcClient jdbc;

    PostgresResultatRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean coursAppartient(Long idCours, Long idEnseignant) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM cours WHERE id_cours = :idCours AND id_enseignant = :idEns)")
                .param("idCours", idCours)
                .param("idEns", idEnseignant)
                .query(Boolean.class)
                .single();
    }

    @Override
    public List<SeanceResumee> seancesCloturees(Long idCours) {
        return jdbc.sql("""
                        SELECT s.id_session, s.date_cloture, z.id_quiz, z.titre, s.est_notee,
                               (SELECT count(*) FROM participant p WHERE p.id_session = s.id_session)
                                   AS nb_participants
                          FROM session_quiz s
                          JOIN quiz z ON z.id_quiz = s.id_quiz
                         WHERE z.id_cours = :idCours AND s.etat = 'CLOTUREE'
                         ORDER BY s.date_cloture DESC NULLS LAST, s.id_session DESC
                        """)
                .param("idCours", idCours)
                .query((l, i) -> new SeanceResumee(l.getLong("id_session"), date(l.getTimestamp("date_cloture")),
                        l.getLong("id_quiz"), l.getString("titre"), l.getBoolean("est_notee"),
                        l.getInt("nb_participants")))
                .list();
    }

    @Override
    public Optional<SeanceConsultee> trouverSeance(Long idSession) {
        return jdbc.sql("""
                        SELECT s.id_session, s.etat, s.est_notee, s.date_cloture, z.titre, c.id_enseignant
                          FROM session_quiz s
                          JOIN quiz z ON z.id_quiz = s.id_quiz
                          JOIN cours c ON c.id_cours = z.id_cours
                         WHERE s.id_session = :idSession
                        """)
                .param("idSession", idSession)
                .query((l, i) -> new SeanceConsultee(l.getLong("id_session"), l.getLong("id_enseignant"),
                        l.getString("titre"), date(l.getTimestamp("date_cloture")), l.getBoolean("est_notee"),
                        EtatSession.valueOf(l.getString("etat"))))
                .optional();
    }

    /** Question lue avant ses propositions et ses paires. */
    private record Entete(Long idQuestion, String enonce, TypeQuestion type) {
    }

    @Override
    public List<QuestionSeance> listerQuestions(Long idSession) {
        // Ordre des pages de la version présentée ; une question dont la page a été retirée depuis passe à la fin.
        List<Entete> entetes = jdbc.sql("""
                        SELECT q.id_question, q.enonce, q.type
                          FROM seance_question sq
                          JOIN session_quiz s ON s.id_session = sq.id_session
                          JOIN question q ON q.id_question = sq.id_question
                          LEFT JOIN page_inseree p ON p.id_version = s.id_version AND p.id_question = q.id_question
                         WHERE sq.id_session = :idSession
                         ORDER BY p.numero_page NULLS LAST, p.ordre NULLS LAST, q.id_question
                        """)
                .param("idSession", idSession)
                .query((l, i) -> new Entete(l.getLong("id_question"), l.getString("enonce"),
                        TypeQuestion.valueOf(l.getString("type"))))
                .list();
        if (entetes.isEmpty()) {
            return List.of();
        }
        List<Long> ids = entetes.stream().map(Entete::idQuestion).toList();

        Map<Long, List<PropositionSeance>> propositions = new HashMap<>();
        jdbc.sql("""
                        SELECT p.id_question, p.id_proposition, p.libelle, i.id_image, i.largeur, i.hauteur
                          FROM proposition p
                          LEFT JOIN image i ON i.id_image = p.id_image AND i.chemin_stockage IS NOT NULL
                         WHERE p.id_question IN (:ids) ORDER BY p.rang, p.id_proposition
                        """)
                .param("ids", ids)
                .query((ResultSet l) -> {
                    Long idImage = l.getObject("id_image", Long.class);
                    propositions.computeIfAbsent(l.getLong("id_question"), id -> new ArrayList<>())
                            .add(new PropositionSeance(l.getLong("id_proposition"), l.getString("libelle"),
                                    idImage == null ? null
                                            : new ImageReponse(idImage, l.getInt("largeur"), l.getInt("hauteur"))));
                });
        Map<Long, Integer> paires = new HashMap<>();
        jdbc.sql("SELECT id_question, count(*) AS nombre FROM paire WHERE id_question IN (:ids) GROUP BY id_question")
                .param("ids", ids)
                .query((ResultSet l) -> {
                    paires.put(l.getLong("id_question"), l.getInt("nombre"));
                });

        return IntStream.range(0, entetes.size())
                .mapToObj(i -> {
                    Entete e = entetes.get(i);
                    return new QuestionSeance(e.idQuestion(), i + 1, e.enonce(), e.type(),
                            propositions.getOrDefault(e.idQuestion(), List.of()),
                            paires.getOrDefault(e.idQuestion(), 0));
                })
                .toList();
    }

    @Override
    public List<ParticipantSeance> listerParticipants(Long idSession) {
        // L'identité n'est même pas lue pour une séance non notée.
        return jdbc.sql("""
                        SELECT p.id_participant, p.pseudonyme, p.identite_verifiee, p.score_total, p.date_entree,
                               CASE WHEN s.est_notee THEN p.prenom END AS prenom,
                               CASE WHEN s.est_notee THEN p.nom END AS nom,
                               CASE WHEN s.est_notee THEN p.identifiant_ldap END AS identifiant_ldap
                          FROM participant p
                          JOIN session_quiz s ON s.id_session = p.id_session
                         WHERE p.id_session = :idSession
                         ORDER BY p.id_participant
                        """)
                .param("idSession", idSession)
                .query((l, i) -> new ParticipantSeance(l.getLong("id_participant"), l.getString("pseudonyme"),
                        identite(l.getString("prenom"), l.getString("nom"), l.getString("identifiant_ldap")),
                        l.getBoolean("identite_verifiee"), l.getInt("score_total"),
                        date(l.getTimestamp("date_entree"))))
                .list();
    }

    /** Réponse lue avant ses propositions cochées. */
    private record Ligne(Long idReponse, Long idParticipant, Long idQuestion, int pointsFinaux, long tempsMs,
                         StatutCorrection statut, int pairesJustes) {
    }

    @Override
    public List<ReponseSeance> listerReponses(Long idSession) {
        // Seulement les questions posées dans la séance (copie figée), comme listerQuestions.
        List<Ligne> lignes = jdbc.sql("""
                        SELECT r.id_reponse, r.id_participant, r.id_question, r.points_finaux, r.temps_reponse_ms,
                               r.statut_correction,
                               (SELECT count(*) FROM reponse_lien l
                                 WHERE l.id_reponse = r.id_reponse AND l.id_paire_gauche = l.id_paire_droite)
                                   AS paires_justes
                          FROM reponse r
                          JOIN participant p ON p.id_participant = r.id_participant
                          JOIN seance_question sq ON sq.id_session = p.id_session AND sq.id_question = r.id_question
                         WHERE p.id_session = :idSession
                         ORDER BY r.id_reponse
                        """)
                .param("idSession", idSession)
                .query((l, i) -> new Ligne(l.getLong("id_reponse"), l.getLong("id_participant"),
                        l.getLong("id_question"), l.getInt("points_finaux"), l.getLong("temps_reponse_ms"),
                        StatutCorrection.valueOf(l.getString("statut_correction")), l.getInt("paires_justes")))
                .list();

        Map<Long, Set<Long>> cochees = new HashMap<>();
        jdbc.sql("""
                        SELECT c.id_reponse, c.id_proposition
                          FROM reponse_choix c
                          JOIN reponse r ON r.id_reponse = c.id_reponse
                          JOIN participant p ON p.id_participant = r.id_participant
                         WHERE p.id_session = :idSession
                        """)
                .param("idSession", idSession)
                .query((ResultSet l) -> {
                    cochees.computeIfAbsent(l.getLong("id_reponse"), id -> new HashSet<>())
                            .add(l.getLong("id_proposition"));
                });

        return lignes.stream()
                .map(l -> new ReponseSeance(l.idParticipant(), l.idQuestion(), l.pointsFinaux(), l.tempsMs(),
                        l.statut(), cochees.getOrDefault(l.idReponse(), Set.of()), l.pairesJustes()))
                .toList();
    }

    /** « Prénom Nom (identifiant) » ; {@code null} si rien n'est connu (quiz non noté ou identité non vérifiée). */
    private static String identite(String prenom, String nom, String identifiant) {
        String nomComplet = Stream.of(prenom, nom)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" "));
        if (identifiant == null || identifiant.isBlank()) {
            return nomComplet.isEmpty() ? null : nomComplet;
        }
        return nomComplet.isEmpty() ? identifiant : nomComplet + " (" + identifiant + ")";
    }

    private static LocalDateTime date(Timestamp horodatage) {
        return horodatage == null ? null : horodatage.toLocalDateTime();
    }
}

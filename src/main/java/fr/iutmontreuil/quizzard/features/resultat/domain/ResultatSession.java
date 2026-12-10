package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Predicate;

import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatParticipant.PointsQuestion;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatQuestion.Repartition;
import fr.iutmontreuil.quizzard.features.seance.domain.ClassementDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.ScoreParticipant;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;

/**
 * Résultats calculés d'une séance terminée (UC17) : par question, par participant, et les cartes de synthèse de E10.
 * Le taux de réussite d'une question (part des participants qui ont eu des points) est distinct du taux par réponse
 * de DESIGN.md §3.3, qui sert au calcul des points.
 *
 * @param participants        du premier au dernier
 * @param nbReponsesAExaminer réponses libres pas encore corrigées : un quiz noté ne doit pas servir à l'évaluation
 *                            tant qu'il en reste
 */
public record ResultatSession(List<ResultatQuestion> questions, List<ResultatParticipant> participants,
                              Synthese synthese, int nbReponsesAExaminer) {

    public ResultatSession {
        questions = List.copyOf(questions);
        participants = List.copyOf(participants);
        Objects.requireNonNull(synthese);
    }

    /**
     * Cartes de synthèse, moyennes simples ; {@code null} quand il n'y a rien à moyenner (le front masque la carte).
     *
     * @param reussiteMoyenne moyenne des taux de réussite des questions, entre 0 et 1
     * @param scoreMoyen      moyenne des scores totaux des participants, arrondie
     * @param tempsMoyenMs    moyenne des temps de toutes les réponses, arrondie
     */
    public record Synthese(Double reussiteMoyenne, Long scoreMoyen, Long tempsMoyenMs) {
    }

    /**
     * Calcule les résultats à partir des lignes lues en base. Fonction pure : aucun accès à la base.
     *
     * <p>Rang : score total décroissant, rang partagé entre ex aequo puis rang suivant sauté (1, 2, 2, 4), ex aequo
     * affichés dans l'ordre alphabétique des pseudonymes (règle du classement de séance, {@link ClassementDeSeance}).
     * L'identité n'est gardée que pour un quiz noté.
     *
     * @param questions dans l'ordre de leur position
     * @throws IllegalArgumentException si une réponse porte sur une question ou un participant inconnus (erreur de
     *                                  programmation : la lecture ne ramène que les réponses de la séance)
     */
    public static ResultatSession calculer(SeanceConsultee seance, List<QuestionSeance> questions,
                                           List<ParticipantSeance> participants, List<ReponseSeance> reponses) {
        Map<Long, List<ReponseSeance>> parQuestion = new LinkedHashMap<>();
        questions.forEach(q -> parQuestion.put(q.idQuestion(), new ArrayList<>()));
        Map<Long, Map<Long, ReponseSeance>> parParticipant = new HashMap<>();
        participants.forEach(p -> parParticipant.put(p.idParticipant(), new HashMap<>()));
        for (ReponseSeance reponse : reponses) {
            List<ReponseSeance> deLaQuestion = parQuestion.get(reponse.idQuestion());
            Map<Long, ReponseSeance> duParticipant = parParticipant.get(reponse.idParticipant());
            if (deLaQuestion == null || duParticipant == null) {
                throw new IllegalArgumentException("Réponse hors de la séance " + seance.idSession());
            }
            deLaQuestion.add(reponse);
            duParticipant.put(reponse.idQuestion(), reponse);
        }

        List<ResultatQuestion> resultatsQuestions = questions.stream()
                .map(q -> resultatQuestion(q, parQuestion.get(q.idQuestion()), participants.size()))
                .toList();
        List<ResultatParticipant> resultatsParticipants = resultatsParticipants(seance, questions, participants,
                parParticipant);

        Synthese synthese = new Synthese(
                moyenne(resultatsQuestions.stream().map(ResultatQuestion::tauxReussite)
                        .filter(Objects::nonNull).mapToDouble(Double::doubleValue).average()),
                arrondi(participants.stream().mapToInt(ParticipantSeance::scoreTotal).average()),
                arrondi(reponses.stream().mapToLong(ReponseSeance::tempsReponseMs).average()));
        int aExaminer = (int) reponses.stream().filter(r -> r.statut() == StatutCorrection.A_EXAMINER).count();
        return new ResultatSession(resultatsQuestions, resultatsParticipants, synthese, aExaminer);
    }

    private static ResultatQuestion resultatQuestion(QuestionSeance question, List<ReponseSeance> reponses,
                                                     int nbParticipants) {
        long reussies = reponses.stream().filter(r -> r.pointsFinaux() > 0).count();
        Double taux = nbParticipants == 0 ? null : (double) reussies / nbParticipants;
        Long tempsMoyen = arrondi(reponses.stream().mapToLong(ReponseSeance::tempsReponseMs).average());
        return new ResultatQuestion(question.idQuestion(), question.position(), question.enonce(), question.type(),
                taux, tempsMoyen, repartition(question, reponses));
    }

    private static List<Repartition> repartition(QuestionSeance question, List<ReponseSeance> reponses) {
        return switch (question.type()) {
            case QCM -> {
                List<Repartition> parProposition = new ArrayList<>();
                List<QuestionSeance.PropositionSeance> propositions = question.propositions();
                for (int i = 0; i < propositions.size(); i++) {
                    Long id = propositions.get(i).idProposition();
                    int nombre = (int) reponses.stream().filter(r -> r.propositionsCochees().contains(id)).count();
                    parProposition.add(new Repartition(lettre(i), propositions.get(i).libelle(), nombre,
                            propositions.get(i).image()));
                }
                yield parProposition;
            }
            case REPONSE_LIBRE -> List.of(
                    new Repartition("ACCEPTEES", "Acceptées", compter(reponses,
                            r -> r.statut() == StatutCorrection.ACCEPTEE_PAR_MOTIF
                                    || r.statut() == StatutCorrection.VALIDEE)),
                    new Repartition("A_EXAMINER", "À examiner", compter(reponses,
                            r -> r.statut() == StatutCorrection.A_EXAMINER)),
                    new Repartition("REFUSEES", "Refusées", compter(reponses,
                            r -> r.statut() == StatutCorrection.REFUSEE)));
            case POINTS_A_RELIER -> List.of(
                    new Repartition("TOUTES", "Toutes les paires", compter(reponses,
                            r -> question.nbPaires() > 0 && r.nbPairesJustes() >= question.nbPaires())),
                    new Repartition("PARTIEL", "Partiel", compter(reponses,
                            r -> r.nbPairesJustes() > 0 && r.nbPairesJustes() < question.nbPaires())),
                    new Repartition("AUCUNE", "Aucune", compter(reponses, r -> r.nbPairesJustes() == 0)));
        };
    }

    private static List<ResultatParticipant> resultatsParticipants(SeanceConsultee seance,
                                                                   List<QuestionSeance> questions,
                                                                   List<ParticipantSeance> participants,
                                                                   Map<Long, Map<Long, ReponseSeance>> reponses) {
        List<ScoreParticipant> scores = participants.stream()
                .map(p -> new ScoreParticipant(p.idParticipant(), p.pseudonyme(), p.scoreTotal(),
                        reponses.get(p.idParticipant()).values().stream()
                                .mapToLong(ReponseSeance::tempsReponseMs).sum(),
                        p.dateEntree(), false, 0, 0))
                .toList();
        Map<Long, Integer> rangs = ClassementDeSeance.rangsALaDerniereCloture(scores, false);
        return participants.stream()
                .map(p -> {
                    Map<Long, ReponseSeance> siennes = reponses.get(p.idParticipant());
                    List<PointsQuestion> points = questions.stream()
                            .map(q -> {
                                ReponseSeance r = siennes.get(q.idQuestion());
                                return new PointsQuestion(q.idQuestion(), r == null ? 0 : r.pointsFinaux());
                            })
                            .toList();
                    return new ResultatParticipant(rangs.get(p.idParticipant()), p.idParticipant(), p.pseudonyme(),
                            seance.estNote() ? p.identite() : null, p.identiteVerifiee(), points, p.scoreTotal());
                })
                .sorted(Comparator.comparingInt(ResultatParticipant::rang)
                        .thenComparing(ResultatParticipant::pseudonyme, ClassementDeSeance.ORDRE_DES_PSEUDONYMES))
                .toList();
    }

    /** A pour la première proposition, B pour la deuxième… puis A1, B1 au-delà de Z. */
    private static String lettre(int indice) {
        String lettre = String.valueOf((char) ('A' + indice % 26));
        return indice < 26 ? lettre : lettre + (indice / 26);
    }

    private static int compter(List<ReponseSeance> reponses, Predicate<ReponseSeance> filtre) {
        return (int) reponses.stream().filter(filtre).count();
    }

    private static Double moyenne(OptionalDouble moyenne) {
        return moyenne.isPresent() ? moyenne.getAsDouble() : null;
    }

    private static Long arrondi(OptionalDouble moyenne) {
        return moyenne.isPresent() ? Math.round(moyenne.getAsDouble()) : null;
    }
}

package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import fr.iutmontreuil.quizzard.features.seance.domain.Motif;
import fr.iutmontreuil.quizzard.features.seance.domain.StatutCorrection;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;

/**
 * Correction des réponses libres d'une question dans une séance (UC16) : ses groupes de réponses identiques et le
 * barème figé au lancement. La décision de l'enseignant prime sur les motifs et s'applique à tout le groupe ; un
 * groupe non tranché garde son statut.
 */
public class CorrectionQuestion {

    private final Long idSession;
    private final QuestionACorriger question;
    private final Map<String, GroupeReponses> groupes = new LinkedHashMap<>();

    public CorrectionQuestion(Long idSession, QuestionACorriger question, List<GroupeReponses> groupes) {
        this.idSession = Objects.requireNonNull(idSession);
        this.question = Objects.requireNonNull(question);
        groupes.forEach(g -> this.groupes.put(g.texteNormalise(), g));
    }

    /**
     * Contrôle que chaque décision vise un groupe existant, <strong>avant</strong> toute modification, puis tranche
     * chaque groupe et fabrique les corrections à enregistrer, datées et attribuées à l'enseignant.
     *
     * @throws GroupeInconnuException si un texte ne correspond à aucun groupe (422)
     */
    public ResultatCorrection appliquer(List<DecisionGroupe> decisions, Long idEnseignant, LocalDateTime maintenant) {
        for (DecisionGroupe decision : decisions) {
            if (!groupes.containsKey(decision.texteNormalise())) {
                throw new GroupeInconnuException();
            }
        }
        List<Correction> corrections = new ArrayList<>();
        List<ReponseACorriger> modifiees = new ArrayList<>();
        for (DecisionGroupe decision : decisions) {
            GroupeReponses groupe = groupes.get(decision.texteNormalise());
            modifiees.addAll(groupe.trancher(decision.decision(), question.bareme(), question.dureeMs()));
            corrections.add(new Correction(null, idSession, question.idQuestion(), groupe.texteNormalise(),
                    decision.decision(), maintenant, idEnseignant));
        }
        return new ResultatCorrection(corrections, modifiees, resteAExaminer());
    }

    /**
     * Groupes à examiner qu'un motif supplémentaire accepterait : l'écran propose « Valider » pour eux. Rien n'est
     * écrit ; le motif n'est pas ajouté à la question, verrouillée depuis la séance.
     *
     * @throws MotifInvalideException si le motif est trop long ou ne se compile pas (422)
     */
    public List<String> groupesAcceptes(Motif motif, VerificateurMotif verificateur) {
        if (!verificateur.estValide(motif)) {
            throw new MotifInvalideException();
        }
        return groupes.values().stream()
                .filter(g -> g.statut() == StatutCorrection.A_EXAMINER)
                .map(GroupeReponses::texteNormalise)
                .filter(texte -> verificateur.accepte(motif, texte))
                .toList();
    }

    /** Réponses encore à examiner : tant qu'il en reste, un quiz noté ne doit pas servir à l'évaluation. */
    public int resteAExaminer() {
        return groupes.values().stream().mapToInt(GroupeReponses::nbAExaminer).sum();
    }

    public List<GroupeReponses> groupes() {
        return List.copyOf(groupes.values());
    }

    public QuestionACorriger question() {
        return question;
    }
}

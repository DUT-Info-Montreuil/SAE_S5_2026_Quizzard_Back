package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.util.Collection;
import java.util.Optional;

import fr.iutmontreuil.quizzard.features.seance.domain.Quiz;

/**
 * Quiz vu par la séance : propriétaire, réglages et questions de la version du cours présentée. Port propre à la
 * feature {@code seance}, qui ne dépend ainsi pas de l'infrastructure des features {@code quiz} et {@code cours}.
 */
public interface QuizDeSeanceRepository {

    /**
     * Verrouille la ligne du quiz jusqu'à la fin de la transaction ({@code SELECT … FOR UPDATE}) : le paramétrage du
     * barème (UC13) prend le même verrou, pour qu'un barème ne change pas pendant qu'une séance démarre. Sans effet
     * si le quiz n'existe pas.
     */
    void verrouiller(Long idQuiz);

    /** Quiz à lancer, avec les questions de la dernière version du cours. Un quiz archivé est introuvable. */
    Optional<Quiz> trouverParId(Long idQuiz);

    /**
     * Vrai si une page de cette version du cours attend que l'enseignant valide sa position (UC6). À lire une fois le
     * quiz verrouillé : l'import d'une version prend le même verrou.
     */
    boolean aDesPositionsAValider(Long idVersion);

    /**
     * Quiz d'une séance déjà lancée, avec les questions de la version présentée, même archivé depuis. La durée de
     * chaque question est celle figée au lancement dans {@code seance_question} (UC5 : le décompte fait foi côté
     * serveur), comme pour le calcul des points (UC9) ; une question absente de la copie prend sa durée actuelle.
     */
    Optional<Quiz> trouverPourSeance(Long idSession, Long idQuiz, Long idVersion);

    /** Verrouille les questions jouées : les modifier n'altérera pas les séances passées (DESIGN.md §4). */
    void verrouillerQuestions(Collection<Long> idQuestions);

    /**
     * Copie le barème et la durée effective (celle de la question, sinon celle du quiz) de chaque question jouée dans
     * {@code seance_question}. Le calcul des points (UC9) et la correction (UC16) lisent cette copie : modifier le
     * barème ensuite (UC13) n'a aucun effet sur une séance lancée ou passée. La position de chaque question (ordre des
     * pages de la version présentée) y est figée aussi : les résultats (UC17) ne bougent pas si une question jouée est
     * modifiée ensuite (QUIZZARD-138).
     */
    void figerBaremes(Long idSession, Collection<Long> idQuestions);
}

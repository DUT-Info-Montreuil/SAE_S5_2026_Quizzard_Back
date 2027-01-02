package fr.iutmontreuil.quizzard.features.cours.application.port;

import java.util.List;
import java.util.Optional;

import fr.iutmontreuil.quizzard.features.cours.domain.Quiz;
import fr.iutmontreuil.quizzard.features.cours.domain.QuizDuCours;

/** Accès aux quiz d'un cours. */
public interface QuizRepository {

    /** Quiz non archivé de ce cours ; vide s'il n'existe pas, est archivé ou appartient à un autre cours. */
    Optional<Quiz> trouverActif(Long idQuiz, Long idCours);

    /** Quiz non archivés du cours, avec ou sans page insérée, par identifiant croissant (ordre de création). */
    List<QuizDuCours> listerActifs(Long idCours);

    /** Nombre de quiz du cours, archivés compris (numérote « Quiz n »). */
    int compterQuiz(Long idCours);

    /** Vrai si une séance de ce quiz est à l'état EN_COURS. */
    boolean estEnSeance(Long idQuiz);

    /**
     * Verrouille les quiz du cours jusqu'à la fin de la transaction (UC6) : aucun n'est lancé (UC7) ni modifié (UC4)
     * pendant l'import d'une version. À appeler une fois le cours verrouillé.
     */
    void verrouillerQuizDuCours(Long idCours);

    /** Vrai si une séance d'un quiz du cours est PREPAREE ou EN_COURS. */
    boolean aUneSeanceOuverte(Long idCours);

    /** Enregistre le quiz s'il est nouveau, puis ses nouvelles questions ; renseigne leurs identifiants. */
    Quiz enregistrer(Quiz quiz);
}

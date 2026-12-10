package fr.iutmontreuil.quizzard.features.quiz.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAMinuter;

/** Lecture et écriture de la durée par défaut d'un quiz (UC5). */
public interface QuizAMinuterRepository {

    /**
     * Quiz non archivé, dont le cours n'est pas archivé et appartient à l'enseignant, avec la durée propre de ses
     * questions non archivées (par identifiant) et la présence d'une séance non terminée. Lecture seule, sans verrou :
     * pour remplir le formulaire de E3.
     *
     * @return vide si le quiz n'existe pas, est archivé ou appartient à un autre enseignant
     */
    Optional<QuizAMinuter> trouver(Long idQuiz, Long idEnseignant);

    /**
     * Comme {@link #trouver}, mais la ligne du quiz reste verrouillée jusqu'à la fin de la transaction
     * ({@code SELECT … FOR UPDATE}), comme pour le barème (UC13) et le lancement d'une séance (UC7).
     *
     * @return vide si le quiz n'existe pas, est archivé ou appartient à un autre enseignant
     */
    Optional<QuizAMinuter> trouverPourModification(Long idQuiz, Long idEnseignant);

    /** Écrit la durée par défaut du quiz, tout de suite, pour qu'une erreur de base remonte ici. */
    void enregistrerDureeParDefaut(QuizAMinuter quiz);
}

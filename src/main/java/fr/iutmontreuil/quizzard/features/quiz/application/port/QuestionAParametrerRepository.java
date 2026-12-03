package fr.iutmontreuil.quizzard.features.quiz.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAParametrer;

/** Lecture et écriture du barème d'une question (UC13). */
public interface QuestionAParametrerRepository {

    /**
     * Question non archivée d'un quiz non archivé, dont le cours appartient à l'enseignant, avec la présence d'une
     * séance non terminée du quiz et la durée par défaut du quiz. Lecture seule, sans verrou : pour remplir le
     * formulaire de E3.
     *
     * @return vide si la question n'existe pas, est archivée ou appartient à un autre enseignant
     */
    Optional<QuestionAParametrer> trouver(Long idQuestion, Long idEnseignant);

    /**
     * Comme {@link #trouver}, mais la ligne du quiz reste verrouillée jusqu'à la fin de la transaction
     * ({@code SELECT … FOR UPDATE}).
     *
     * @return vide si la question n'existe pas, est archivée ou appartient à un autre enseignant
     */
    Optional<QuestionAParametrer> trouverPourModification(Long idQuestion, Long idEnseignant);

    /** Écrit le barème et la durée de la question, tout de suite, pour qu'une erreur de base remonte ici. */
    void enregistrerBareme(QuestionAParametrer question);
}

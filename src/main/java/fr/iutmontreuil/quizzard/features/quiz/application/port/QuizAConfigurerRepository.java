package fr.iutmontreuil.quizzard.features.quiz.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.quiz.domain.QuizAConfigurer;

/** Lecture et écriture du déroulé d'un quiz et des écrans intermédiaires de ses questions (UC14). */
public interface QuizAConfigurerRepository {

    /**
     * Quiz non archivé, d'un cours non archivé qui appartient à l'enseignant, avec son déroulé, les écrans de ses
     * questions non archivées et la présence d'une séance non terminée. Lecture seule, sans verrou : pour remplir la
     * barre du quiz de E3.
     *
     * @return vide si le quiz n'existe pas, est archivé ou appartient à un autre enseignant
     */
    Optional<QuizAConfigurer> trouver(Long idQuiz, Long idEnseignant);

    /**
     * Comme {@link #trouver}, mais la ligne du quiz reste verrouillée jusqu'à la fin de la transaction
     * ({@code SELECT … FOR UPDATE}), comme au lancement d'une séance.
     *
     * @return vide si le quiz n'existe pas, est archivé ou appartient à un autre enseignant
     */
    Optional<QuizAConfigurer> trouverPourModification(Long idQuiz, Long idEnseignant);

    /**
     * Écrit les quatre colonnes du déroulé du quiz et remplace les écrans des questions modifiées
     * ({@link QuizAConfigurer#sequencesModifiees}), tout de suite, pour qu'une erreur de base remonte ici.
     */
    void enregistrerDeroule(QuizAConfigurer quiz);
}

package fr.iutmontreuil.quizzard.features.quiz.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuLu;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAEditer;

/** Lecture et écriture du contenu d'une question (UC4). */
public interface QuestionAEditerRepository {

    /**
     * Question non archivée d'un quiz non archivé, dont le cours appartient à l'enseignant, avec son contenu, son
     * image, l'indicateur {@code verrouillee} et la présence d'une séance non terminée du quiz. Lecture seule, sans
     * verrou : pour remplir l'éditeur E3.
     *
     * @return vide si la question n'existe pas, est archivée ou appartient à un autre enseignant
     */
    Optional<QuestionAEditer> trouver(Long idQuestion, Long idEnseignant);

    /**
     * Comme {@link #trouver}, mais la ligne du quiz reste verrouillée jusqu'à la fin de la transaction
     * ({@code SELECT … FOR UPDATE}), comme pour le barème (UC13) et le lancement d'une séance (UC7).
     */
    Optional<QuestionAEditer> trouverPourModification(Long idQuestion, Long idEnseignant);

    /**
     * Contenu enregistré de la question, avec les identifiants de ses lignes, pour la réponse. Le propriétaire a déjà
     * été vérifié par {@link #trouver} ou {@link #trouverPourModification}.
     */
    ContenuLu lire(Long idQuestion);

    /**
     * Écrit le type, l'énoncé et les points partiels, remplace le contenu (suppression puis insertion des lignes
     * {@code proposition}, {@code paire} ou {@code motif}) et met à jour {@code image.id_question} : l'ancienne image
     * redevient orpheline, la nouvelle reçoit la question. Écrit tout de suite, pour qu'une erreur de base remonte ici.
     */
    void enregistrerContenu(QuestionAEditer question);

    /**
     * Insère la copie d'une question verrouillée avec son contenu, le barème et la durée de l'ancienne, copie ses
     * écrans intermédiaires, rattache l'image de la copie, archive l'ancienne et fait pointer vers la copie la page
     * de quiz de la dernière version du cours.
     *
     * @return identifiant de la copie
     */
    Long enregistrerCopie(QuestionAEditer ancienne, QuestionAEditer copie);
}

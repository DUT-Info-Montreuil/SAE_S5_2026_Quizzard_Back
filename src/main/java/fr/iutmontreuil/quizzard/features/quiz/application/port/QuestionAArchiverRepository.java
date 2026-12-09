package fr.iutmontreuil.quizzard.features.quiz.application.port;

import java.time.LocalDateTime;
import java.util.Optional;

import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAArchiver;

/** Archivage d'une question depuis l'éditeur E3 ({@code DELETE /api/questions/{idQuestion}}). */
public interface QuestionAArchiverRepository {

    /**
     * Question non archivée d'un quiz et d'un cours non archivés, dont le cours appartient à l'enseignant, avec la
     * présence d'une séance non terminée du quiz. Verrouille la ligne du cours puis celle du quiz jusqu'à la fin de la
     * transaction ({@code SELECT … FOR UPDATE}) : les pages du cours ne bougent pas pendant le retrait, et une séance
     * ne se lance pas pendant l'archivage.
     *
     * @return vide si la question n'existe pas, est archivée ou appartient à un autre enseignant
     */
    Optional<QuestionAArchiver> trouverPourArchivage(Long idQuestion, Long idEnseignant);

    /**
     * Archive la question ({@code archivee = TRUE}) sans rien effacer : son contenu, ses images et ses réponses
     * restent avec elle. Retire la page qui la présente dans la dernière version du cours, renumérote les pages
     * restées au même endroit et, si une page a été retirée, marque le cours modifié. Les versions passées gardent
     * leurs pages.
     *
     * @return nombre de pages retirées (0 ou 1)
     */
    int archiver(QuestionAArchiver question, LocalDateTime maintenant);
}

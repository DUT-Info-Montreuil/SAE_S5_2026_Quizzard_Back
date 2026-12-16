package fr.iutmontreuil.quizzard.features.classement.application.dto;

/**
 * Quiz d'un enseignant avec son cours, tel que la feature classement le lit.
 *
 * @param archive      quiz archivé (son historique reste classable)
 * @param coursArchive cours archivé par l'administrateur (UC20)
 */
public record QuizDecrit(Long idQuiz, String titre, boolean archive, Long idCours, String titreCours,
                         boolean coursArchive) {
}

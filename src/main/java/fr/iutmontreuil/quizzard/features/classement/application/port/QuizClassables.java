package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDecrit;

/** Lecture des quiz et de leurs cours, sans dépendre de l'infrastructure des features cours et quiz. */
public interface QuizClassables {

    /** Parmi {@code idQuiz}, ceux qui existent et appartiennent à l'enseignant (archivés compris). */
    Set<Long> appartenantA(Long idEnseignant, Collection<Long> idQuiz);

    /** Quiz demandés avec leur cours, triés par titre de cours puis par quiz. */
    List<QuizDecrit> decrire(Collection<Long> idQuiz);

    /** Tous les quiz de l'enseignant avec leur cours, triés par titre de cours puis par quiz. */
    List<QuizDecrit> listerDeLEnseignant(Long idEnseignant);
}

package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDuClassement;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneCumulee;

/**
 * Détail d'un classement (E4) : réponse de {@code GET}, {@code POST} et {@code PUT}. Pseudonymes et scores
 * seulement, jamais une identité.
 */
record ClassementResponse(Long idClassement, String nom, boolean cumule, int nombreQuiz, int nombreCours,
                          int nombreParticipants, List<Quiz> quiz, List<Ligne> lignes) {

    record Quiz(Long idQuiz, String titre, boolean archive, Long idCours, String titreCours, int nombreSeances) {

        static Quiz de(QuizDuClassement q) {
            return new Quiz(q.idQuiz(), q.titre(), q.archive(), q.idCours(), q.titreCours(), q.nombreSeances());
        }
    }

    record Ligne(int rang, String pseudonyme, int scoreTotal, int nombreSeances) {

        static Ligne de(LigneCumulee l) {
            return new Ligne(l.rang(), l.pseudonyme(), l.scoreTotal(), l.nombreSeances());
        }
    }

    static ClassementResponse de(ClassementDetaille c) {
        return new ClassementResponse(c.idClassement(), c.nom(), c.cumule(), c.quiz().size(), c.nombreCours(),
                c.classement().nombreParticipants(), c.quiz().stream().map(Quiz::de).toList(),
                c.classement().lignes().stream().map(Ligne::de).toList());
    }
}

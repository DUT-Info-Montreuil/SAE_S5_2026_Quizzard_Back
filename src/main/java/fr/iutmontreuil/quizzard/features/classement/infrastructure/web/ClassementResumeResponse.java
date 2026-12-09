package fr.iutmontreuil.quizzard.features.classement.infrastructure.web;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;

/** Élément de {@code GET /api/classements} (E4, élément 1). */
record ClassementResumeResponse(Long idClassement, String nom, int nombreQuiz, int nombreCours) {

    static ClassementResumeResponse de(ClassementResume c) {
        return new ClassementResumeResponse(c.idClassement(), c.nom(), c.nombreQuiz(), c.nombreCours());
    }
}

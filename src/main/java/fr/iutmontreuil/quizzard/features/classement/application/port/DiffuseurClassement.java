package fr.iutmontreuil.quizzard.features.classement.application.port;

import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;

/**
 * Diffusion temps réel du classement projeté (UC12).
 * <p>
 * Le dossier de conception prévoit aussi l'envoi du résultat personnel ({@code /user/queue/resultat}) : il est déjà
 * envoyé par l'UC7 à la clôture de la question, avec la même règle de classement. Il n'est donc pas envoyé une
 * seconde fois ici ; l'étudiant le relit par {@code GET /api/public/sessions/{codeAcces}/classement/moi}.
 */
public interface DiffuseurClassement {

    /**
     * Classement complet à l'écran projeté sur {@code /topic/sessions/{codeAcces}/classement}, même corps que
     * {@code GET /api/sessions/{idSession}/classement} ; abonnement refusé aux étudiants. Un échec d'envoi n'est pas
     * levé : l'écran relit le classement par l'API.
     */
    void diffuserClassement(String codeAcces, ClassementProjete classement);
}

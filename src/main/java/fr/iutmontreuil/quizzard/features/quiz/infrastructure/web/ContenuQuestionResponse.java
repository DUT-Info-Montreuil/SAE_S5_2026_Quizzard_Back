package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;

/**
 * Contenu d'une question (UC4), lu ou enregistré, pour l'éditeur E3 et son aperçu. Contient les bonnes réponses :
 * seul l'enseignant propriétaire reçoit cette réponse.
 *
 * @param idQuestionRemplacee ancienne question, verrouillée, remplacée par la copie {@code idQuestion} ; {@code null}
 *                            si la question a été modifiée sur place
 * @param verrouillee         vrai si la question a déjà été jouée : une modification créera une nouvelle version
 * @param image               image de la question, ou {@code null}
 * @param complete            faux pour un brouillon : le lancement du quiz sera refusé
 * @param manques             ce qui manque, à afficher dans l'aperçu
 * @param pointsPartielsDesactives vrai si le passage en réponse libre a remis les points partiels à faux
 */
record ContenuQuestionResponse(Long idQuestion, Long idQuestionRemplacee, TypeQuestion type, String enonce,
                               boolean verrouillee, List<Proposition> propositions, List<Paire> paires,
                               List<Motif> motifs, ImageApercu image, boolean complete, List<String> manques,
                               boolean pointsPartielsDesactives) {

    record Proposition(Long idProposition, String libelle, boolean estCorrecte, int rang, ImageApercu image) {
    }

    record Paire(Long idPaire, String elementGauche, String elementDroit, ImageApercu imageGauche,
                 ImageApercu imageDroite) {
    }

    record Motif(Long idMotif, String motif, ModeMotif modeMotif) {
    }

    /** @param url route qui sert le fichier à l'enseignant ({@code GET /api/images/{idImage}}) */
    record ImageApercu(Long idImage, String url, int largeur, int hauteur) {
    }
}

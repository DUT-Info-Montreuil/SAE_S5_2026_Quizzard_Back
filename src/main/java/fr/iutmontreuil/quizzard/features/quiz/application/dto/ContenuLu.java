package fr.iutmontreuil.quizzard.features.quiz.application.dto;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.domain.TypeQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.ModeMotif;

/**
 * Contenu enregistré d'une question (UC4), avec les identifiants de ses lignes, pour l'aperçu de E3. Contient les
 * bonnes réponses : réservé à l'enseignant propriétaire.
 *
 * @param verrouillee vrai si la question a déjà été jouée : la modifier en créera une copie
 * @param image       image de la question, ou {@code null}
 */
public record ContenuLu(Long idQuestion, TypeQuestion type, String enonce, boolean verrouillee,
                        List<Proposition> propositions, List<Paire> paires, List<Motif> motifs, ImageLue image) {

    public ContenuLu {
        propositions = List.copyOf(propositions);
        paires = List.copyOf(paires);
        motifs = List.copyOf(motifs);
    }

    /** @param image image de la proposition, ou {@code null} */
    public record Proposition(Long idProposition, String libelle, boolean estCorrecte, int rang, ImageLue image) {
    }

    /** @param imageGauche image de l'élément de gauche, ou {@code null} ; de même pour {@code imageDroite} */
    public record Paire(Long idPaire, String elementGauche, String elementDroit, ImageLue imageGauche,
                        ImageLue imageDroite) {
    }

    public record Motif(Long idMotif, String motif, ModeMotif modeMotif) {
    }

    public record ImageLue(Long idImage, int largeur, int hauteur) {
    }
}

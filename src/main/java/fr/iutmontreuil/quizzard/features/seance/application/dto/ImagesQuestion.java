package fr.iutmontreuil.quizzard.features.seance.application.dto;

import java.util.Map;

/**
 * Dimensions des images d'une question jouée (tickets 145 et 146) : celle de la question, celles de ses propositions
 * (QCM) et celles de ses éléments à relier. Le front réserve la place avec ces dimensions puis lit les fichiers sur les
 * routes publiques de la séance ; ni le chemin de stockage ni l'identifiant de l'image ne sortent du serveur.
 *
 * @param question       image de la question, ou {@code null}
 * @param propositions   images des propositions, par identifiant de proposition
 * @param elementsGauche images des éléments de gauche, par identifiant de paire
 * @param elementsDroite images des éléments de droite, par identifiant de paire
 */
public record ImagesQuestion(Dimensions question, Map<Long, Dimensions> propositions,
                             Map<Long, Dimensions> elementsGauche, Map<Long, Dimensions> elementsDroite) {

    /** Question sans aucune image. */
    public static final ImagesQuestion AUCUNE = new ImagesQuestion(null, Map.of(), Map.of(), Map.of());

    public ImagesQuestion {
        propositions = Map.copyOf(propositions);
        elementsGauche = Map.copyOf(elementsGauche);
        elementsDroite = Map.copyOf(elementsDroite);
    }

    /** Image de la proposition, ou {@code null}. */
    public Dimensions proposition(Long idProposition) {
        return propositions.get(idProposition);
    }

    /** Image de l'élément de gauche de la paire, ou {@code null}. */
    public Dimensions elementGauche(Long idPaire) {
        return elementsGauche.get(idPaire);
    }

    /** Image de l'élément de droite de la paire, ou {@code null}. */
    public Dimensions elementDroite(Long idPaire) {
        return elementsDroite.get(idPaire);
    }

    public record Dimensions(int largeur, int hauteur) {
    }
}

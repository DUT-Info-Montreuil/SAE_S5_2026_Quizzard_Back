package fr.iutmontreuil.quizzard.features.seance.application.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import fr.iutmontreuil.quizzard.features.seance.application.dto.ImagesQuestion.Dimensions;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.PaireDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionDeSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/**
 * Question telle qu'elle est projetée et envoyée aux étudiants : sans aucune réponse attendue (ni
 * {@code estCorrecte}, ni paires, ni motifs). Pour les points à relier, les deux colonnes sont mélangées séparément
 * avec la graine secrète de la question dans la séance ({@link ElementsARelier}), comme la lecture d'état de l'UC9 :
 * même ordre pour tous et à chaque rechargement.
 *
 * @param echeance       échéance sur l'horloge du serveur, ou {@code null} si la question est close
 * @param propositions   propositions d'un QCM, dans leur rang d'affichage (vide sinon)
 * @param choixMultiple  vrai si plusieurs propositions sont correctes (QCM seulement)
 * @param elementsGauche éléments de gauche (points à relier), désignés par leur place dans la colonne
 * @param elementsDroite éléments de droite (points à relier), désignés par leur place dans la colonne
 * @param image          dimensions de l'image de la question (ticket 146), ou {@code null}
 */
public record QuestionProjetee(
        Long idQuestion,
        int position,
        TypeQuestion type,
        String enonce,
        int dureeSec,
        LocalDateTime echeance,
        List<Element> propositions,
        boolean choixMultiple,
        List<Element> elementsGauche,
        List<Element> elementsDroite,
        Dimensions image) {

    /**
     * Élément affichable : un identifiant, un libellé et, pour une proposition de QCM ou un élément à relier
     * (ticket 145), les dimensions de son image ou {@code null}.
     */
    public record Element(Long id, String libelle, Dimensions image) {

        public Element(Long id, String libelle) {
            this(id, libelle, null);
        }
    }

    /**
     * @param images dimensions des images de la question et de ses réponses (tickets 145 et 146)
     * @param graine graine secrète du mélange des colonnes à relier ({@code seance_question})
     */
    public static QuestionProjetee de(QuestionDeSeance question, int position, LocalDateTime echeance,
                                      ImagesQuestion images, long graine) {
        List<Element> propositions = List.of();
        boolean choixMultiple = false;
        List<Element> gauche = List.of();
        List<Element> droite = List.of();
        switch (question.type()) {
            case QCM -> {
                propositions = question.propositions().stream()
                        .map(p -> new Element(p.idProposition(), p.libelle(), images.proposition(p.idProposition())))
                        .toList();
                choixMultiple = question.choixMultiple();
            }
            case POINTS_A_RELIER -> {
                Map<Long, PaireDeSeance> paires = question.paires().stream()
                        .collect(java.util.stream.Collectors.toMap(PaireDeSeance::idPaire, Function.identity()));
                ElementsARelier elements = ElementsARelier.melanger(paires.keySet(), graine);
                gauche = elements.ordreGauche().stream()
                        .map(id -> new Element(elements.idGauche(id), paires.get(id).elementGauche(),
                                images.elementGauche(id)))
                        .toList();
                droite = elements.ordreDroite().stream()
                        .map(id -> new Element(elements.idDroite(id), paires.get(id).elementDroit(),
                                images.elementDroite(id)))
                        .toList();
            }
            case REPONSE_LIBRE -> {
                // Ni motif ni réponse attendue : l'énoncé suffit.
            }
        }
        return new QuestionProjetee(question.idQuestion(), position, question.type(), question.enonce(),
                question.dureeSec(), echeance, propositions, choixMultiple, gauche, droite, images.question());
    }
}

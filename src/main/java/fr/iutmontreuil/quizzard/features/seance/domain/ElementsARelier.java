package fr.iutmontreuil.quizzard.features.seance.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Les deux colonnes d'une question « points à relier » telles que les étudiants les voient. Chaque colonne est
 * mélangée séparément avec une graine secrète, propre à la question dans la séance ({@code seance_question}), et
 * chaque élément est désigné par sa place dans sa colonne (1, 2…). L'identifiant d'un élément ne dit donc rien de
 * l'élément qui lui correspond de l'autre côté : seul le serveur, qui garde la graine, retrouve les paires.
 * <p>
 * Même graine, même ordre : tous les étudiants et l'écran projeté voient les mêmes colonnes, à chaque rechargement.
 */
public final class ElementsARelier {

    /** Identifiants des paires, dans l'ordre d'affichage de chaque colonne. */
    private final List<Long> gauche;
    private final List<Long> droite;

    private ElementsARelier(List<Long> gauche, List<Long> droite) {
        this.gauche = List.copyOf(gauche);
        this.droite = List.copyOf(droite);
    }

    /** @param idPaires paires de la question, dans n'importe quel ordre */
    public static ElementsARelier melanger(Collection<Long> idPaires, long graine) {
        List<Long> triees = idPaires.stream().sorted().toList();
        List<Long> gauche = new ArrayList<>(triees);
        Collections.shuffle(gauche, new Random(graine));
        List<Long> droite = new ArrayList<>(triees);
        Collections.shuffle(droite, new Random(~graine));
        return new ElementsARelier(gauche, droite);
    }

    /** Paires dans l'ordre d'affichage de la colonne de gauche. */
    public List<Long> ordreGauche() {
        return gauche;
    }

    /** Paires dans l'ordre d'affichage de la colonne de droite. */
    public List<Long> ordreDroite() {
        return droite;
    }

    /** Identifiant montré pour l'élément de gauche de la paire : sa place dans la colonne, à partir de 1. */
    public long idGauche(Long idPaire) {
        return gauche.indexOf(idPaire) + 1L;
    }

    /** Identifiant montré pour l'élément de droite de la paire. */
    public long idDroite(Long idPaire) {
        return droite.indexOf(idPaire) + 1L;
    }

    /** Paire de l'élément de gauche montré sous cet identifiant, ou {@code null} s'il n'existe pas. */
    public Long paireGauche(Long idElement) {
        return paire(gauche, idElement);
    }

    /** Paire de l'élément de droite montré sous cet identifiant, ou {@code null} s'il n'existe pas. */
    public Long paireDroite(Long idElement) {
        return paire(droite, idElement);
    }

    /**
     * Lien tracé par l'étudiant (identifiants d'éléments) traduit en paires ; un élément inconnu devient
     * {@code null}, ce que la validation de la réponse refuse.
     */
    public Lien versPaires(Lien lien) {
        return lien == null ? null : new Lien(paireGauche(lien.gauche()), paireDroite(lien.droite()));
    }

    private static Long paire(List<Long> colonne, Long idElement) {
        if (idElement == null || idElement < 1 || idElement > colonne.size()) {
            return null;
        }
        return colonne.get((int) (idElement - 1));
    }
}

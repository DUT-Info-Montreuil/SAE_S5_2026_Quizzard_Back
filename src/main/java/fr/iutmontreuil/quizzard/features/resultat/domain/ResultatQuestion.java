package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.List;

import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/**
 * Résultats d'une question de la séance (UC17, E10 élément 2).
 *
 * @param tauxReussite part des participants de la séance qui ont obtenu des points (ceux qui n'ont pas répondu
 *                     comptent pour 0), entre 0 et 1 ; {@code null} si la séance n'a aucun participant
 * @param tempsMoyenMs moyenne des temps de réponse mesurés par le serveur ; {@code null} sans réponse
 * @param repartition  une valeur par proposition (QCM), « acceptées / à examiner / refusées » (réponse libre) ou
 *                     « toutes les paires / partiel / aucune » (points à relier)
 */
public record ResultatQuestion(Long idQuestion, int position, String enonce, TypeQuestion type, Double tauxReussite,
                               Long tempsMoyenMs, List<Repartition> repartition) {

    public ResultatQuestion {
        repartition = List.copyOf(repartition);
    }

    /**
     * @param cle     lettre de la proposition (A, B…) ou code de la catégorie
     * @param nombre  réponses de la catégorie
     * @param image   image de la proposition (QCM, ticket 145), ou {@code null}
     */
    public record Repartition(String cle, String libelle, int nombre, ImageReponse image) {

        public Repartition(String cle, String libelle, int nombre) {
            this(cle, libelle, nombre, null);
        }
    }
}

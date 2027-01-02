package fr.iutmontreuil.quizzard.features.administration.domain;

import java.time.Instant;

/**
 * Cours ou quiz vu par l'administrateur : un titre, une taille et des dates, jamais une réponse, un score ni l'identité
 * d'un étudiant.
 *
 * @param numeroVersion      dernière version du cours, {@code null} pour un quiz
 * @param enseignant         nom affiché du propriétaire (« J. Martin »)
 * @param tailleOctets       fichiers encore présents ; un cours compte aussi les images de ses quiz, car sa suppression
 *                           les libère : les lignes ne s'additionnent pas
 * @param nombreSeances      séances clôturées
 * @param dateDerniereSeance clôture la plus récente, {@code null} sans séance
 */
public record Contenu(TypeContenu type, Long id, String titre, Integer numeroVersion, String enseignant,
                      long tailleOctets, int nombreSeances, Instant dateDerniereSeance, boolean archive) {
}

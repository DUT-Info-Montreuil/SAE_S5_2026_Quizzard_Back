package fr.iutmontreuil.quizzard.features.resultat.domain;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Identité d'un étudiant d'un quiz noté (UC17, UC18) ; chaque valeur est {@code null} si elle est inconnue (entrée en
 * identité non vérifiée). Visible du seul enseignant propriétaire, jamais dans les logs : {@code toString()} la masque.
 */
public record IdentiteEtudiant(String prenom, String nom, String identifiant) {

    /** « Prénom Nom (identifiant) », réduit à ce qui est connu ; {@code null} si rien n'est connu. */
    public String libelle() {
        String nomComplet = Stream.of(prenom, nom)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" "));
        if (identifiant == null || identifiant.isBlank()) {
            return nomComplet.isEmpty() ? null : nomComplet;
        }
        return nomComplet.isEmpty() ? identifiant : nomComplet + " (" + identifiant + ")";
    }

    @Override
    public String toString() {
        return "IdentiteEtudiant[masquée]";
    }
}

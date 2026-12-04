package fr.iutmontreuil.quizzard.features.resultat.application.port;

import java.util.List;

import fr.iutmontreuil.quizzard.features.resultat.domain.Correction;

/** Décisions de l'enseignant (table {@code correction}). */
public interface CorrectionRepository {

    /**
     * Enregistre les décisions ; une décision déjà prise pour le même groupe (séance, question, texte normalisé) est
     * remplacée.
     *
     * @return les corrections avec leur identifiant
     */
    List<Correction> enregistrer(List<Correction> corrections);
}

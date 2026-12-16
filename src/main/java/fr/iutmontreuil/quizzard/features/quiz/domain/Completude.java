package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.List;

/**
 * Complétude d'une question (UC4), calculée par le domaine et jamais stockée : une question incomplète reste un
 * brouillon, que l'éditeur E3 signale et dont le quiz ne peut pas être lancé (UC7).
 *
 * @param manques ce qui manque, en phrases à afficher ; vide si la question est complète
 */
public record Completude(boolean complete, List<String> manques) {

    public Completude {
        manques = List.copyOf(manques);
    }

    public static Completude de(List<String> manques) {
        return new Completude(manques.isEmpty(), manques);
    }
}

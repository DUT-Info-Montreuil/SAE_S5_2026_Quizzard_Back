package fr.iutmontreuil.quizzard.features.resultat.application.port;

import java.util.List;

import fr.iutmontreuil.quizzard.features.resultat.domain.GroupeReponses;
import fr.iutmontreuil.quizzard.features.resultat.domain.ReponseACorriger;

/** Réponses libres d'une question dans une séance (UC16). */
public interface ReponseLibreRepository {

    /**
     * Réponses de la question données par les participants de la séance, regroupées par texte normalisé
     * ({@code TexteReponse.normaliser}) : les groupes les plus nombreux d'abord.
     */
    List<GroupeReponses> trouverGroupes(Long idSession, Long idQuestion);

    /**
     * Écrit le statut, les points finaux et la correction appliquée des réponses, en une écriture groupée. Les points
     * calculés à la réception ne sont jamais modifiés.
     */
    void mettreAJour(List<ReponseACorriger> reponses);
}

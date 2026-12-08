package fr.iutmontreuil.quizzard.shared.application.port;

/**
 * Publication d'un événement métier vers les autres features (par exemple
 * {@link fr.iutmontreuil.quizzard.shared.application.evenement.QuestionCloturee}), sans les connaître. Appelée dans
 * la transaction du cas d'usage : un écouteur qui attend la validation de la transaction ne reçoit rien si elle est
 * annulée.
 */
public interface PublicateurEvenements {

    void publier(Object evenement);
}

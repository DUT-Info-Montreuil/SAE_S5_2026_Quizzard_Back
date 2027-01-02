package fr.iutmontreuil.quizzard.features.administration.application.port;

import java.util.List;

import fr.iutmontreuil.quizzard.features.administration.domain.ActionAdministration;

/** Lecture des actions d'administration conservées par {@code JournalEvenements.actionSensible}. */
public interface JournalAdministration {

    /** Les dernières actions, de la plus récente à la plus ancienne. */
    List<ActionAdministration> dernieres(int nombre);
}

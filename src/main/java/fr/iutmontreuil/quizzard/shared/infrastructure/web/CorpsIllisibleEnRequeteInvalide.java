package fr.iutmontreuil.quizzard.shared.infrastructure.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Sur une méthode de contrôleur : un corps JSON illisible ou une valeur du mauvais type ({@code "oui"} pour un
 * booléen) reçoit 400 {@code REQUETE_INVALIDE} « Certaines valeurs sont invalides. », comme un champ refusé par
 * {@code @Valid}, au lieu du 400 sans code des autres routes. Demandé par le cahier de recette de l'UC14 ; la
 * correspondance avec le statut reste dans {@link GestionnaireErreurs}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface CorpsIllisibleEnRequeteInvalide {
}

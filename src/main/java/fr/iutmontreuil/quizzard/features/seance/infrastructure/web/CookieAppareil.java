package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import java.util.UUID;

import org.springframework.http.ResponseCookie;

import fr.iutmontreuil.quizzard.features.seance.application.port.LimiteurEntrees;

/**
 * Cookie qui reconnaît le navigateur d'un étudiant d'une entrée à l'autre (QUIZZARD-81). Il ne contient qu'un
 * identifiant aléatoire, qui n'est ni enregistré en base ni journalisé. Il ne donne aucun droit : l'accès à la séance
 * reste contrôlé par le jeton de participant.
 */
final class CookieAppareil {

    static final String NOM = "quizzard_appareil";

    private CookieAppareil() {
    }

    /** Identifiant reçu, ou un nouveau si le cookie est absent ou illisible. */
    static UUID lire(String valeur) {
        try {
            return valeur == null ? UUID.randomUUID() : UUID.fromString(valeur);
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }

    /** Valeur de l'en-tête {@code Set-Cookie}, envoyée seulement aux routes d'entrée. */
    static String ecrire(UUID appareil, boolean https) {
        return ResponseCookie.from(NOM, appareil.toString())
                .httpOnly(true)
                .secure(https)
                .sameSite("Lax")
                .path("/api/public/sessions")
                .maxAge(LimiteurEntrees.CONSERVATION)
                .build().toString();
    }
}

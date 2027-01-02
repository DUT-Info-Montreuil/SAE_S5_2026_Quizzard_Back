package fr.iutmontreuil.quizzard.features.compte.infrastructure.web;

/** @param token jeton à renvoyer dans l'en-tête {@code X-XSRF-TOKEN} */
record JetonCsrfResponse(String token) {
}

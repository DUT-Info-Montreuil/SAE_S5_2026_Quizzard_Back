package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.util.List;

/** Groupes « à examiner » qu'un motif testé accepte (UC16) : l'écran leur propose « Valider ». */
record MotifTesteResponse(List<String> groupesAcceptes) {
}

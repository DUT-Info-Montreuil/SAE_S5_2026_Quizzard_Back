package fr.iutmontreuil.quizzard.features.administration.infrastructure.web;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import fr.iutmontreuil.quizzard.features.administration.domain.ActionAdministration;
import fr.iutmontreuil.quizzard.features.administration.domain.TypeAction;

/** Ligne du journal de E12. Espace libéré en octets. */
record ActionResponse(OffsetDateTime date, TypeAction action, String nom, Long espaceLibere, Integer nombreSeances) {

    static ActionResponse de(ActionAdministration a, ZoneId fuseau) {
        return new ActionResponse(a.date().atZone(fuseau).toOffsetDateTime(), a.action(), a.nom(), a.espaceLibere(),
                a.nombreSeances());
    }
}

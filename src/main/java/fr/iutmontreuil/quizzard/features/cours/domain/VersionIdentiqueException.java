package fr.iutmontreuil.quizzard.features.cours.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/** Le PDF envoyé est déjà la dernière version du cours : 409. Code {@code VERSION_IDENTIQUE} (UC6). */
public class VersionIdentiqueException extends ExceptionConflit {

    public static final String CODE = "VERSION_IDENTIQUE";

    public VersionIdentiqueException() {
        super("Ce PDF est déjà la version actuelle du cours.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

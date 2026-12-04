package fr.iutmontreuil.quizzard.features.cours.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionConflit;

/**
 * L'enseignant a déjà importé ce PDF dans un cours non archivé : 409 {@code DOUBLON_COURS}. Le front propose de
 * renvoyer le fichier avec {@code confirmerDoublon}.
 * <p>
 * Le titre du cours existant n'est montré qu'à l'enseignant ({@link #messageClient()}) : le message de l'exception,
 * celui des logs, ne le contient pas (QUIZZARD-63).
 */
public class DoublonCoursException extends ExceptionConflit {

    private final String titreCoursExistant;

    public DoublonCoursException(String titreCoursExistant) {
        super("PDF déjà importé dans un autre cours : confirmation demandée.");
        this.titreCoursExistant = titreCoursExistant;
    }

    @Override
    public String messageClient() {
        return "Vous avez déjà importé ce PDF dans le cours « " + titreCoursExistant + " ». Importer quand même ?";
    }

    @Override
    public String code() {
        return "DOUBLON_COURS";
    }
}

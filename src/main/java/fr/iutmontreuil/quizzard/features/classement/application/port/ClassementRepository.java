package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;

/** Lecture des classements d'un enseignant (aucune écriture : la création viendra avec l'UC10). */
public interface ClassementRepository {

    /** Classements de l'enseignant, triés par nom ; vide s'il n'en a pas. */
    List<ClassementResume> listerParEnseignant(Long idEnseignant);
}

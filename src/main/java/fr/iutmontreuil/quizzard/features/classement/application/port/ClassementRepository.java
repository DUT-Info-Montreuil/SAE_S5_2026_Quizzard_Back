package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.util.List;
import java.util.Optional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.NomClassementDejaUtiliseException;

/** Classements enregistrés (tables {@code classement} et {@code classement_quiz}). */
public interface ClassementRepository {

    /** Classements de l'enseignant, triés par nom. */
    List<ClassementResume> listerDeLEnseignant(Long idEnseignant);

    /** Classement de l'enseignant ; vide s'il n'existe pas ou appartient à un autre enseignant. */
    Optional<Classement> trouverDeLEnseignant(Long idClassement, Long idEnseignant);

    /** Comme {@link #trouverDeLEnseignant}, en verrouillant la ligne jusqu'à la fin de la transaction. */
    Optional<Classement> trouverPourModification(Long idClassement, Long idEnseignant);

    /**
     * Vrai si l'enseignant a déjà un classement de ce nom, majuscules et minuscules confondues.
     *
     * @param idClassementExclu classement en cours de modification, ou {@code null}
     */
    boolean nomDejaUtilise(Long idEnseignant, String nom, Long idClassementExclu);

    /**
     * Enregistre un nouveau classement et ses quiz reliés, puis lui donne son identifiant.
     *
     * @throws NomClassementDejaUtiliseException si un enregistrement concurrent a pris le même nom
     */
    void creer(Classement classement);

    /**
     * Enregistre le nom et les quiz reliés d'un classement existant.
     *
     * @throws NomClassementDejaUtiliseException si un enregistrement concurrent a pris le même nom
     */
    void mettreAJour(Classement classement);

    /** Supprime le classement et ses liaisons aux quiz (ses pages sont retirées avant, par {@link PagesClassement}). */
    void supprimer(Long idClassement);
}

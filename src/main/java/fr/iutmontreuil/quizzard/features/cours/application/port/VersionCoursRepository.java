package fr.iutmontreuil.quizzard.features.cours.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.cours.domain.VersionImportee;

/** Versions d'un cours existant (UC6). */
public interface VersionCoursRepository {

    /** Version de numéro le plus élevé, avec son empreinte. À lire une fois le cours verrouillé. */
    Optional<VersionImportee> derniere(Long idCours);

    /**
     * Enregistre une nouvelle version, en forçant l'écriture pour qu'une erreur soit détectée avant la fin du cas
     * d'usage.
     *
     * @return la version avec son identifiant
     */
    VersionImportee enregistrer(Long idCours, VersionImportee version);
}

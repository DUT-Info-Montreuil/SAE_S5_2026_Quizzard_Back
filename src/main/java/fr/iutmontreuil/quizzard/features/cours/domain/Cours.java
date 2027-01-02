package fr.iutmontreuil.quizzard.features.cours.domain;

/**
 * Cours d'un enseignant, vu pour une modification : seule sa dernière version accepte de nouvelles pages.
 *
 * @param derniereVersion version de numéro le plus élevé
 */
public record Cours(Long idCours, Long idEnseignant, boolean archive, VersionCours derniereVersion) {

    /**
     * Vérifie que le cours est modifiable et que la version visée est sa dernière version.
     *
     * @return la dernière version
     * @throws CoursArchiveException   si le cours est archivé
     * @throws VersionPerimeeException si la version visée n'est pas la dernière (ou n'est pas de ce cours)
     */
    public VersionCours versionModifiable(Long idVersion) {
        if (archive) {
            throw new CoursArchiveException();
        }
        if (derniereVersion == null || !derniereVersion.idVersion().equals(idVersion)) {
            throw new VersionPerimeeException();
        }
        return derniereVersion;
    }

    /**
     * Vérifie que le cours accepte ce PDF comme nouvelle version (UC6). Un second envoi du même PDF est signalé comme
     * identique, même si la version a changé entre-temps.
     *
     * @param idVersionLue dernière version au moment où les textes ont été lus, avant le verrou
     * @param derniere     dernière version, relue après le verrou
     * @param empreinte    SHA-256 du nouveau fichier
     * @throws CoursArchiveException     si le cours est archivé
     * @throws VersionIdentiqueException si le PDF est déjà la dernière version
     * @throws VersionPerimeeException   si une autre version a été importée entre-temps
     */
    public void verifierNouvelleVersion(Long idVersionLue, VersionImportee derniere, String empreinte) {
        if (archive) {
            throw new CoursArchiveException();
        }
        if (derniere.empreinte().equals(empreinte)) {
            throw new VersionIdentiqueException();
        }
        if (!derniere.idVersion().equals(idVersionLue)) {
            throw new VersionPerimeeException();
        }
    }
}

package fr.iutmontreuil.quizzard.features.cours.infrastructure.persistance;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import fr.iutmontreuil.quizzard.features.cours.application.port.VersionCoursRepository;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionImportee;

/** Adaptateur du port {@link VersionCoursRepository}, sur les mêmes entités que l'import d'un cours (UC2). */
@Repository
class PostgresVersionCoursRepository implements VersionCoursRepository {

    private final VersionCoursJpaRepository versions;

    PostgresVersionCoursRepository(VersionCoursJpaRepository versions) {
        this.versions = versions;
    }

    @Override
    public Optional<VersionImportee> derniere(Long idCours) {
        return versions.findFirstByIdCoursOrderByNumeroDesc(idCours).map(CoursEntityMapper::versDomaine);
    }

    @Override
    public VersionImportee enregistrer(Long idCours, VersionImportee version) {
        return CoursEntityMapper.versDomaine(versions.saveAndFlush(CoursEntityMapper.versEntite(version, idCours)));
    }
}

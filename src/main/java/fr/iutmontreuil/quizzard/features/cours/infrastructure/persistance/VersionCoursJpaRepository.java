package fr.iutmontreuil.quizzard.features.cours.infrastructure.persistance;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface VersionCoursJpaRepository extends JpaRepository<VersionCoursEntity, Long> {

    List<VersionCoursEntity> findByIdCoursOrderByNumero(Long idCours);

    Optional<VersionCoursEntity> findFirstByIdCoursOrderByNumeroDesc(Long idCours);
}

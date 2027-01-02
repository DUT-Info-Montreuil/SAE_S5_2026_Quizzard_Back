package fr.iutmontreuil.quizzard.features.compte.application.port;

import java.util.Optional;

import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;

public interface EnseignantRepository {

    Optional<Enseignant> trouverParIdentifiant(String identifiant);
}

package fr.iutmontreuil.quizzard.features.compte.application;

import org.springframework.stereotype.Service;

import fr.iutmontreuil.quizzard.features.compte.application.port.EnseignantRepository;
import fr.iutmontreuil.quizzard.features.compte.domain.Enseignant;
import fr.iutmontreuil.quizzard.features.compte.domain.ProfilIntrouvableException;

/** Profil du compte connecté (UC1) : relu en base, pour suivre un changement de nom ou de rôle. */
@Service
public class LireProfilUseCase {

    private final EnseignantRepository enseignants;

    public LireProfilUseCase(EnseignantRepository enseignants) {
        this.enseignants = enseignants;
    }

    /** @throws ProfilIntrouvableException le compte n'existe plus (401) */
    public Enseignant executer(String identifiant) {
        return enseignants.trouverParIdentifiant(identifiant).orElseThrow(ProfilIntrouvableException::new);
    }
}

package fr.iutmontreuil.quizzard.features.administration.application.port;

import java.util.List;
import java.util.Set;

import fr.iutmontreuil.quizzard.features.administration.domain.Contenu;
import fr.iutmontreuil.quizzard.features.administration.domain.ImageLibre;

/** Ce que la base sait de l'espace occupé. Aucune méthode ne lit une donnée d'étudiant. */
public interface ContenusRepository {

    /** Cours et quiz de tous les enseignants, du plus volumineux au plus léger ; à taille égale, par titre. */
    List<Contenu> listerContenus();

    /** Chemins de tous les fichiers enregistrés et non supprimés : PDF et images, utilisées ou non. */
    Set<String> cheminsConnus();

    /** Images sans question, qu'aucune proposition ni paire n'utilise. */
    List<ImageLibre> imagesSansQuestion();

    /** Place prise en base par les séances et leurs réponses, en octets. */
    long tailleHistorique();
}

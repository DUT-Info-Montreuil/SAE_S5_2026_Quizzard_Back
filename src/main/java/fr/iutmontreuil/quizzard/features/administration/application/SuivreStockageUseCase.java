package fr.iutmontreuil.quizzard.features.administration.application;

import java.time.Clock;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.administration.application.port.ContenusRepository;
import fr.iutmontreuil.quizzard.features.administration.application.port.JournalAdministration;
import fr.iutmontreuil.quizzard.features.administration.application.port.ParcoursStockage;
import fr.iutmontreuil.quizzard.features.administration.domain.ActionAdministration;
import fr.iutmontreuil.quizzard.features.administration.domain.Contenu;
import fr.iutmontreuil.quizzard.features.administration.domain.FichierDisque;
import fr.iutmontreuil.quizzard.features.administration.domain.FichierOrphelin;
import fr.iutmontreuil.quizzard.features.administration.domain.OccupationStockage;
import fr.iutmontreuil.quizzard.features.administration.domain.RegleOrphelins;
import fr.iutmontreuil.quizzard.features.administration.domain.SeuilAlerte;
import fr.iutmontreuil.quizzard.features.administration.domain.Volume;
import fr.iutmontreuil.quizzard.features.cours.application.StockageFichierException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC19 « Suivre l'espace de stockage » (écran E12) : une méthode par bloc de l'écran, pour que l'échec de l'une ne
 * bloque pas les autres. Le rôle administrateur est contrôlé par Spring Security sur {@code /api/admin/**}.
 */
@Service
public class SuivreStockageUseCase {

    private static final int NOMBRE_ACTIONS = 50;

    private final ParcoursStockage parcours;
    private final ContenusRepository contenus;
    private final JournalAdministration actions;
    private final JournalEvenements journal;
    private final SeuilAlerte seuil;
    private final Clock horloge;

    public SuivreStockageUseCase(ParcoursStockage parcours, ContenusRepository contenus,
                                 JournalAdministration actions, JournalEvenements journal, SeuilAlerte seuil,
                                 Clock horloge) {
        this.parcours = parcours;
        this.contenus = contenus;
        this.actions = actions;
        this.journal = journal;
        this.seuil = seuil;
        this.horloge = horloge;
    }

    /**
     * Occupation du disque. Seule lecture journalisée ({@code stockage_consulte}) : le front ne l'appelle qu'à
     * l'ouverture de E12.
     *
     * @throws StockageFichierException dossier de stockage illisible (500)
     */
    @Transactional
    public OccupationStockage occupation() {
        Volume volume = parcours.volume();
        long orphelins = orphelins().stream().mapToLong(FichierOrphelin::tailleOctets).sum();
        OccupationStockage occupation = new OccupationStockage(volume.totalOctets(), volume.utiliseOctets(),
                contenus.tailleHistorique(), orphelins, seuil);
        journal.actionSensible("stockage_consulte", Map.of());
        return occupation;
    }

    @Transactional(readOnly = true)
    public List<Contenu> contenus() {
        return contenus.listerContenus();
    }

    /** @throws StockageFichierException dossier de stockage illisible (500) */
    @Transactional(readOnly = true)
    public List<FichierOrphelin> orphelins() {
        // Le disque avant la base : un fichier rangé entre les deux lectures n'est pas pris pour un orphelin.
        List<FichierDisque> fichiers = parcours.fichiers();
        return RegleOrphelins.orphelins(fichiers, contenus.cheminsConnus(), contenus.imagesSansQuestion(),
                horloge.instant());
    }

    @Transactional(readOnly = true)
    public List<ActionAdministration> journal() {
        return actions.dernieres(NOMBRE_ACTIONS);
    }
}

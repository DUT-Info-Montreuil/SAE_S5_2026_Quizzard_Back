package fr.iutmontreuil.quizzard.features.cours.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.cours.application.dto.InfosClassement;
import fr.iutmontreuil.quizzard.features.cours.application.dto.InsererPageClassementDto;
import fr.iutmontreuil.quizzard.features.cours.application.dto.PageClassementInseree;
import fr.iutmontreuil.quizzard.features.cours.application.port.CoursRepository;
import fr.iutmontreuil.quizzard.features.cours.application.port.PageInsereeRepository;
import fr.iutmontreuil.quizzard.features.cours.domain.ClassementIntrouvableException;
import fr.iutmontreuil.quizzard.features.cours.domain.Cours;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursArchiveException;
import fr.iutmontreuil.quizzard.features.cours.domain.CoursIntrouvableException;
import fr.iutmontreuil.quizzard.features.cours.domain.EmplacementInvalideException;
import fr.iutmontreuil.quizzard.features.cours.domain.FichierVersion;
import fr.iutmontreuil.quizzard.features.cours.domain.PageAReappliquer;
import fr.iutmontreuil.quizzard.features.cours.domain.PageClassement;
import fr.iutmontreuil.quizzard.features.cours.domain.PageInseree;
import fr.iutmontreuil.quizzard.features.cours.domain.PageInseree.TypePage;
import fr.iutmontreuil.quizzard.features.cours.domain.PagePlacee;
import fr.iutmontreuil.quizzard.features.cours.domain.PageProposee;
import fr.iutmontreuil.quizzard.features.cours.domain.PageQuiz;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionCours;
import fr.iutmontreuil.quizzard.features.cours.domain.VersionPerimeeException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** UC11 avec des doublures en mémoire : scénario nominal et chaque ligne métier du tableau des cas d'erreur. */
class InsererPageClassementUseCaseTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long COURS = 1L;
    private static final Long VERSION = 10L;
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC);

    private final Map<Long, Cours> lesCours = new HashMap<>();
    private final Map<Long, Long> proprietaireClassement = new HashMap<>();
    private final List<PageClassement> lesPages = new ArrayList<>();
    private final List<String> evenements = new ArrayList<>();
    private final List<Map<String, Object>> champsJournal = new ArrayList<>();
    private LocalDateTime coursModifieLe;
    private long prochainId = 100;
    private InsererPageClassementUseCase useCase;

    @BeforeEach
    void preparer() {
        lesCours.put(COURS, new Cours(COURS, ENSEIGNANT, false, new VersionCours(VERSION, 1, 12)));
        proprietaireClassement.put(3L, ENSEIGNANT);
        proprietaireClassement.put(4L, 99L);
        useCase = new InsererPageClassementUseCase(() -> ENSEIGNANT, new Cours_(), new Pages_(),
                (idClassement, idEnseignant) -> Optional.ofNullable(proprietaireClassement.get(idClassement))
                        .filter(idEnseignant::equals)
                        .map(_ -> new InfosClassement(idClassement, "Classement " + idClassement)),
                new Journal_(), HORLOGE);
    }

    private PageClassementInseree inserer(int page, int ordre, Long idClassement) {
        return useCase.executer(new InsererPageClassementDto(COURS, VERSION, page, ordre, idClassement,
                "  fin   de page "));
    }

    @Test
    void la_page_est_creee_avec_son_classement_son_repere_et_la_liste_a_jour() {
        PageClassementInseree resultat = inserer(6, 0, 3L);

        assertThat(resultat.page().idPage()).isNotNull();
        assertThat(resultat.page().idClassement()).isEqualTo(3L);
        assertThat(resultat.page().repereTexte()).isEqualTo("fin de page");
        assertThat(resultat.page().valide()).isTrue();
        assertThat(resultat.classement().nom()).isEqualTo("Classement 3");
        assertThat(resultat.pages()).extracting(PageInseree::type).containsExactly(TypePage.CLASSEMENT);
        assertThat(coursModifieLe).isEqualTo(LocalDateTime.now(HORLOGE));
        assertThat(evenements).containsExactly("page_classement_inseree");
        assertThat(champsJournal.getFirst()).containsOnlyKeys("idCours", "idVersion", "idPage", "idClassement");
    }

    @Test
    void le_meme_classement_s_insere_a_plusieurs_endroits_en_decalant_les_rangs() {
        inserer(4, 0, 3L);
        inserer(4, 0, 3L);
        assertThat(lesPages).extracting(PageClassement::ordre).containsExactlyInAnyOrder(0, 1);
    }

    @Test
    void un_classement_d_un_autre_enseignant_ou_inexistant_est_introuvable_et_rien_n_est_cree() {
        assertThatThrownBy(() -> inserer(4, 0, 4L)).isInstanceOf(ClassementIntrouvableException.class);
        assertThatThrownBy(() -> inserer(4, 0, 404L)).isInstanceOf(ClassementIntrouvableException.class);
        assertThat(lesPages).isEmpty();
        assertThat(coursModifieLe).isNull();
    }

    @Test
    void un_cours_d_un_autre_enseignant_est_introuvable() {
        lesCours.put(COURS, new Cours(COURS, 99L, false, new VersionCours(VERSION, 1, 12)));
        assertThatThrownBy(() -> inserer(4, 0, 3L)).isInstanceOf(CoursIntrouvableException.class);
    }

    @Test
    void un_cours_archive_refuse_l_insertion() {
        lesCours.put(COURS, new Cours(COURS, ENSEIGNANT, true, new VersionCours(VERSION, 1, 12)));
        assertThatThrownBy(() -> inserer(4, 0, 3L)).isInstanceOf(CoursArchiveException.class);
    }

    @Test
    void une_version_qui_n_est_plus_la_derniere_est_refusee() {
        lesCours.put(COURS, new Cours(COURS, ENSEIGNANT, false, new VersionCours(11L, 2, 12)));
        assertThatThrownBy(() -> inserer(4, 0, 3L)).isInstanceOf(VersionPerimeeException.class);
    }

    @Test
    void un_emplacement_hors_du_cours_est_refuse_sans_rien_creer() {
        assertThatThrownBy(() -> inserer(13, 0, 3L)).isInstanceOf(EmplacementInvalideException.class);
        assertThatThrownBy(() -> inserer(4, 1, 3L)).isInstanceOf(EmplacementInvalideException.class);
        assertThat(lesPages).isEmpty();
    }

    @Test
    void la_fabrique_refuse_une_page_sans_classement() {
        assertThatThrownBy(() -> PageClassement.creer(VERSION, 1, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(PageClassement.creer(VERSION, 1, 0, "   ", 3L).repereTexte()).isNull();
    }

    // ---- Doublures ----

    private class Cours_ implements CoursRepository {
        @Override
        public Optional<Cours> trouverPourModification(Long idCours, Long idEnseignant) {
            return Optional.ofNullable(lesCours.get(idCours)).filter(c -> c.idEnseignant().equals(idEnseignant));
        }

        @Override
        public void marquerModifie(Long idCours, LocalDateTime maintenant) {
            coursModifieLe = maintenant;
        }

        @Override
        public Optional<Cours> trouver(Long idCours, Long idEnseignant) {
            return trouverPourModification(idCours, idEnseignant);
        }

        @Override
        public boolean versionAppartient(Long idVersion, Long idCours) {
            return VERSION.equals(idVersion);
        }

        @Override
        public Optional<FichierVersion> fichierDe(Long idVersion, Long idCours) {
            throw new UnsupportedOperationException();
        }
    }

    private class Pages_ implements PageInsereeRepository {
        @Override
        public int compterAuMemeEndroit(Long idVersion, int numeroPage) {
            return (int) lesPages.stream().filter(p -> p.numeroPage() == numeroPage).count();
        }

        @Override
        public void decalerOrdres(Long idVersion, int numeroPage, int aPartirDe) {
            List<PageClassement> decalees = lesPages.stream()
                    .filter(p -> p.numeroPage() == numeroPage && p.ordre() >= aPartirDe)
                    .map(p -> {
                        PageClassement copie = PageClassement.creer(p.idVersion(), p.numeroPage(), p.ordre() + 1,
                                p.repereTexte(), p.idClassement());
                        copie.identifier(p.idPage());
                        return copie;
                    }).toList();
            lesPages.removeIf(p -> p.numeroPage() == numeroPage && p.ordre() >= aPartirDe);
            lesPages.addAll(decalees);
        }

        @Override
        public PageQuiz enregistrer(PageQuiz page) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PageClassement enregistrer(PageClassement page) {
            page.identifier(prochainId++);
            lesPages.add(page);
            return page;
        }

        @Override
        public List<PageInseree> listerParVersion(Long idVersion) {
            return lesPages.stream()
                    .map(p -> new PageInseree(p.idPage(), p.numeroPage(), p.ordre(), TypePage.CLASSEMENT, null, null,
                            null, p.idClassement(), "Classement " + p.idClassement(), true, null, null))
                    .toList();
        }

        @Override
        public List<PageAReappliquer> listerAReappliquer(Long idVersion) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void enregistrerProposees(Long idVersion, List<PageProposee> pages) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int validerPositions(Long idVersion) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<PagePlacee> trouverParId(Long idPage) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int compterAuMemeEndroitSauf(Long idVersion, int numeroPage, Long idPageExclue) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void decalerOrdresSauf(Long idVersion, int numeroPage, int aPartirDe, Long idPageExclue) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void placer(Long idPage, int numeroPage, int ordre) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void supprimer(Long idPage) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void recaler(Long idVersion, int numeroPage, Long idPageExclue) {
            throw new UnsupportedOperationException();
        }
    }

    private class Journal_ implements JournalEvenements {
        @Override
        public void evenement(String nom, Map<String, Object> champs) {
            evenements.add(nom);
            champsJournal.add(champs);
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
        }
    }
}

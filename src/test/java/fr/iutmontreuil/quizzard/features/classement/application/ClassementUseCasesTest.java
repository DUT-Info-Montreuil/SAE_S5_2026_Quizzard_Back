package fr.iutmontreuil.quizzard.features.classement.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementResume;
import fr.iutmontreuil.quizzard.features.classement.application.dto.CoursClassable;
import fr.iutmontreuil.quizzard.features.classement.application.dto.EnregistrerClassementDto;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizClassable;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDecrit;
import fr.iutmontreuil.quizzard.features.classement.application.dto.QuizDuClassement;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.ParticipationsRepository;
import fr.iutmontreuil.quizzard.features.classement.application.port.QuizClassables;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementIntrouvableException;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementSansQuizException;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneCumulee;
import fr.iutmontreuil.quizzard.features.classement.domain.NomClassementDejaUtiliseException;
import fr.iutmontreuil.quizzard.features.classement.domain.Participation;
import fr.iutmontreuil.quizzard.features.classement.domain.QuizIntrouvableException;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/** Cas d'usage de l'UC10 avec des doublures en mémoire : scénario nominal, propriétaire et cas d'erreur. */
class ClassementUseCasesTest {

    private static final Long ENSEIGNANT = 7L;
    private static final Long AUTRE = 99L;
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 1, 10, 0);

    private final Map<Long, Classement> lesClassements = new LinkedHashMap<>();
    private final Map<Long, QuizDecrit> lesQuiz = new LinkedHashMap<>();
    private final Map<Long, Long> proprietaireQuiz = new HashMap<>();
    private final List<Participation> lesParticipations = new ArrayList<>();
    private final Map<Long, Integer> pagesParClassement = new HashMap<>();
    private final List<String> evenements = new ArrayList<>();
    private final List<Map<String, Object>> champsEvenements = new ArrayList<>();
    private final List<String> refus = new ArrayList<>();
    private final List<String> actionsSensibles = new ArrayList<>();
    private final List<Map<String, Object>> champsSensibles = new ArrayList<>();
    private LocalDateTime pagesRetireesLe;
    private long prochainId = 100;

    private CreerClassementUseCase creer;
    private ConsulterClassementUseCase consulter;
    private ModifierClassementUseCase modifier;
    private SupprimerClassementUseCase supprimer;
    private ListerClassementsUseCase lister;
    private ListerQuizClassablesUseCase listerQuiz;

    @BeforeEach
    void preparer() {
        quiz(1L, "Quiz 1", 10L, "Programmation", ENSEIGNANT);
        quiz(2L, "Quiz 2", 10L, "Programmation", ENSEIGNANT);
        quiz(3L, "Relier", 20L, "Structures", ENSEIGNANT);
        quiz(4L, "Quiz de l'autre", 30L, "Autre cours", AUTRE);

        lesParticipations.add(new Participation(1L, 50L, null, "Alice", 1000, 0, T0));
        lesParticipations.add(new Participation(1L, 50L, null, "Bob", 800, 0, T0.plusMinutes(1)));
        lesParticipations.add(new Participation(3L, 60L, null, "Alice", 500, 0, T0.plusDays(1)));
        lesParticipations.add(new Participation(3L, 60L, null, "Chloé", 900, 0, T0.plusDays(1)));

        Depot depot = new Depot();
        Quiz_ quiz = new Quiz_();
        ParticipationsRepository participations = idQuiz -> lesParticipations.stream()
                .filter(p -> idQuiz.contains(p.idQuiz())).toList();
        Journal_ journal = new Journal_();
        LectureDetailClassement detail = new LectureDetailClassement(quiz, participations);
        VerificationQuizRelies verification = new VerificationQuizRelies(quiz, journal);

        creer = new CreerClassementUseCase(() -> ENSEIGNANT, depot, verification, detail, journal);
        consulter = new ConsulterClassementUseCase(() -> ENSEIGNANT, depot, detail);
        modifier = new ModifierClassementUseCase(() -> ENSEIGNANT, depot, verification, detail, journal);
        supprimer = new SupprimerClassementUseCase(() -> ENSEIGNANT, depot, (idClassement, maintenant) -> {
            pagesRetireesLe = maintenant;
            return Objects.requireNonNullElse(pagesParClassement.remove(idClassement), 0);
        }, journal, HORLOGE);
        lister = new ListerClassementsUseCase(() -> ENSEIGNANT, depot);
        listerQuiz = new ListerQuizClassablesUseCase(() -> ENSEIGNANT, quiz, participations);
    }

    private void quiz(Long id, String titre, Long idCours, String titreCours, Long proprietaire) {
        lesQuiz.put(id, new QuizDecrit(id, titre, false, idCours, titreCours, false));
        proprietaireQuiz.put(id, proprietaire);
    }

    private ClassementDetaille creer(String nom, Long... idQuiz) {
        return creer.executer(new EnregistrerClassementDto(nom, List.of(idQuiz)));
    }

    // ---- Créer ----

    @Test
    void un_classement_cumule_additionne_les_quiz_de_cours_differents() {
        ClassementDetaille d = creer("Semestre 5", 1L, 3L);

        assertThat(d.idClassement()).isNotNull();
        assertThat(d.cumule()).isTrue();
        assertThat(d.nombreCours()).isEqualTo(2);
        assertThat(d.quiz()).extracting(QuizDuClassement::idQuiz).containsExactly(1L, 3L);
        assertThat(d.quiz()).extracting(QuizDuClassement::nombreSeances).containsExactly(1, 1);
        assertThat(d.classement().lignes()).extracting(LigneCumulee::pseudonyme)
                .containsExactly("Alice", "Chloé", "Bob");
        assertThat(d.classement().lignes()).extracting(LigneCumulee::scoreTotal).containsExactly(1500, 900, 800);
        assertThat(lesClassements).containsKey(d.idClassement());
        assertThat(evenements).containsExactly("classement_cree");
        // Critère CA7 : ces quatre champs seulement, jamais le nom du classement (QUIZZARD-169).
        assertThat(champsEvenements).containsExactly(Map.of("idClassement", d.idClassement(), "cumule", true,
                "nombreQuiz", 2, "nombreCours", 2));
        assertThat(actionsSensibles).isEmpty();
    }

    @Test
    void un_classement_d_un_seul_quiz_est_simple() {
        ClassementDetaille d = creer("Quiz 1", 1L);

        assertThat(d.cumule()).isFalse();
        assertThat(d.classement().nombreParticipants()).isEqualTo(2);
    }

    @Test
    void un_quiz_d_un_autre_enseignant_ou_inexistant_refuse_la_liaison_sans_rien_creer() {
        assertThatThrownBy(() -> creer("Pirate", 1L, 4L)).isInstanceOf(QuizIntrouvableException.class);
        assertThatThrownBy(() -> creer("Fantome", 404L)).isInstanceOf(QuizIntrouvableException.class);

        assertThat(lesClassements).isEmpty();
        assertThat(refus).containsExactly("liaison_quiz_refusee", "liaison_quiz_refusee");
    }

    @Test
    void un_nom_deja_utilise_par_l_enseignant_est_refuse_majuscules_confondues() {
        creer("Semestre 5", 1L);

        assertThatThrownBy(() -> creer("SEMESTRE 5", 2L)).isInstanceOf(NomClassementDejaUtiliseException.class);
        assertThat(lesClassements).hasSize(1);
    }

    @Test
    void le_meme_nom_qu_un_classement_d_un_autre_enseignant_est_accepte() {
        Classement deLAutre = Classement.existant(1L, AUTRE, "Semestre 5", List.of(4L));
        lesClassements.put(1L, deLAutre);

        assertThat(creer("Semestre 5", 1L).idClassement()).isNotEqualTo(1L);
    }

    // ---- Consulter ----

    @Test
    void le_classement_d_un_autre_enseignant_est_introuvable() {
        lesClassements.put(1L, Classement.existant(1L, AUTRE, "Autre", List.of(4L)));

        assertThatThrownBy(() -> consulter.executer(1L)).isInstanceOf(ClassementIntrouvableException.class);
        assertThatThrownBy(() -> consulter.executer(404L)).isInstanceOf(ClassementIntrouvableException.class);
    }

    @Test
    void les_lignes_sont_recalculees_a_chaque_lecture() {
        Long id = creer("Quiz 1", 1L).idClassement();
        lesParticipations.add(new Participation(1L, 51L, null, "Bob", 900, 0, T0.plusDays(2)));

        assertThat(consulter.executer(id).classement().lignes()).extracting(LigneCumulee::pseudonyme)
                .containsExactly("Bob", "Alice");
    }

    // ---- Modifier ----

    @Test
    void delier_un_quiz_recalcule_le_classement() {
        Long id = creer("Semestre 5", 1L, 3L).idClassement();

        ClassementDetaille d = modifier.executer(id, new EnregistrerClassementDto("Semestre 5", List.of(3L)));

        assertThat(d.cumule()).isFalse();
        assertThat(d.classement().lignes()).extracting(LigneCumulee::pseudonyme).containsExactly("Chloé", "Alice");
        assertThat(lesClassements.get(id).idQuiz()).containsExactly(3L);
        assertThat(evenements).containsExactly("classement_cree", "classement_modifie");
    }

    @Test
    void renommer_en_gardant_son_propre_nom_est_permis_mais_pas_celui_d_un_autre_classement() {
        Long id = creer("Semestre 5", 1L).idClassement();
        creer("Révisions", 2L);

        assertThat(modifier.executer(id, new EnregistrerClassementDto("semestre 5", List.of(1L))).nom())
                .isEqualTo("semestre 5");
        assertThatThrownBy(() -> modifier.executer(id, new EnregistrerClassementDto("Révisions", List.of(1L))))
                .isInstanceOf(NomClassementDejaUtiliseException.class);
    }

    @Test
    void relier_un_quiz_d_un_autre_enseignant_est_refuse_et_rien_ne_change() {
        Long id = creer("Semestre 5", 1L).idClassement();

        assertThatThrownBy(() -> modifier.executer(id, new EnregistrerClassementDto("Semestre 5", List.of(1L, 4L))))
                .isInstanceOf(QuizIntrouvableException.class);
        assertThat(lesClassements.get(id).idQuiz()).containsExactly(1L);
    }

    @Test
    void delier_tous_les_quiz_est_refuse() {
        Long id = creer("Semestre 5", 1L).idClassement();

        assertThatThrownBy(() -> modifier.executer(id, new EnregistrerClassementDto("Semestre 5", List.of())))
                .isInstanceOf(ClassementSansQuizException.class);
    }

    @Test
    void modifier_le_classement_d_un_autre_enseignant_est_introuvable() {
        lesClassements.put(1L, Classement.existant(1L, AUTRE, "Autre", List.of(4L)));

        assertThatThrownBy(() -> modifier.executer(1L, new EnregistrerClassementDto("Volé", List.of(1L))))
                .isInstanceOf(ClassementIntrouvableException.class);
        assertThat(lesClassements.get(1L).nom()).isEqualTo("Autre");
    }

    // ---- Supprimer ----

    @Test
    void supprimer_retire_le_classement_et_ses_pages_et_journalise_l_action() {
        Long id = creer("Semestre 5", 1L).idClassement();
        pagesParClassement.put(id, 2);

        supprimer.executer(id);

        assertThat(lesClassements).doesNotContainKey(id);
        assertThat(pagesParClassement).doesNotContainKey(id);
        assertThat(pagesRetireesLe).isEqualTo(LocalDateTime.now(HORLOGE));
        assertThat(actionsSensibles).containsExactly("classement_supprime");
        assertThat(champsSensibles.getFirst()).containsEntry("cible", "classement " + id)
                .containsEntry("pagesRetirees", 2);
    }

    @Test
    void supprimer_le_classement_d_un_autre_enseignant_est_introuvable_et_ne_retire_rien() {
        lesClassements.put(1L, Classement.existant(1L, AUTRE, "Autre", List.of(4L)));
        pagesParClassement.put(1L, 1);

        assertThatThrownBy(() -> supprimer.executer(1L)).isInstanceOf(ClassementIntrouvableException.class);
        assertThat(lesClassements).containsKey(1L);
        assertThat(pagesParClassement).containsKey(1L);
        assertThat(actionsSensibles).isEmpty();
    }

    // ---- Listes ----

    @Test
    void la_liste_ne_contient_que_les_classements_de_l_enseignant() {
        lesClassements.put(1L, Classement.existant(1L, AUTRE, "Autre", List.of(4L)));
        creer("Semestre 5", 1L, 3L);

        assertThat(lister.executer()).singleElement().satisfies(r -> {
            assertThat(r.nom()).isEqualTo("Semestre 5");
            assertThat(r.nombreQuiz()).isEqualTo(2);
            assertThat(r.nombreCours()).isEqualTo(2);
        });
    }

    @Test
    void les_quiz_a_cocher_sont_groupes_par_cours_avec_leurs_participants() {
        List<CoursClassable> cours = listerQuiz.executer();

        assertThat(cours).extracting(CoursClassable::titre).containsExactly("Programmation", "Structures");
        assertThat(cours.getFirst().quiz()).extracting(QuizClassable::idQuiz).containsExactly(1L, 2L);
        assertThat(cours.getFirst().quiz()).extracting(QuizClassable::nombreParticipants).containsExactly(2, 0);
        assertThat(cours.get(1).quiz()).extracting(QuizClassable::nombreParticipants).containsExactly(2);
    }

    // ---- Doublures ----

    private class Depot implements ClassementRepository {
        @Override
        public List<ClassementResume> listerDeLEnseignant(Long idEnseignant) {
            return lesClassements.values().stream().filter(c -> c.idEnseignant().equals(idEnseignant))
                    .map(c -> new ClassementResume(c.idClassement(), c.nom(), c.idQuiz().size(),
                            (int) c.idQuiz().stream().map(q -> lesQuiz.get(q).idCours()).distinct().count()))
                    .toList();
        }

        @Override
        public Optional<Classement> trouverDeLEnseignant(Long idClassement, Long idEnseignant) {
            // Copie : une modification refusée ne doit pas toucher l'état « enregistré ».
            return Optional.ofNullable(lesClassements.get(idClassement))
                    .filter(c -> c.idEnseignant().equals(idEnseignant))
                    .map(c -> Classement.existant(c.idClassement(), c.idEnseignant(), c.nom(), c.idQuiz()));
        }

        @Override
        public Optional<Classement> trouverPourModification(Long idClassement, Long idEnseignant) {
            return trouverDeLEnseignant(idClassement, idEnseignant);
        }

        @Override
        public boolean nomDejaUtilise(Long idEnseignant, String nom, Long idClassementExclu) {
            return lesClassements.values().stream()
                    .anyMatch(c -> c.idEnseignant().equals(idEnseignant)
                            && c.nom().toLowerCase(Locale.ROOT).equals(nom.toLowerCase(Locale.ROOT))
                            && !c.idClassement().equals(idClassementExclu));
        }

        @Override
        public void creer(Classement classement) {
            classement.identifier(prochainId++);
            lesClassements.put(classement.idClassement(), classement);
        }

        @Override
        public void mettreAJour(Classement classement) {
            lesClassements.put(classement.idClassement(), classement);
        }

        @Override
        public void supprimer(Long idClassement) {
            lesClassements.remove(idClassement);
        }
    }

    private class Quiz_ implements QuizClassables {
        @Override
        public Set<Long> appartenantA(Long idEnseignant, Collection<Long> idQuiz) {
            return idQuiz.stream().filter(id -> idEnseignant.equals(proprietaireQuiz.get(id)))
                    .collect(Collectors.toSet());
        }

        @Override
        public List<QuizDecrit> decrire(Collection<Long> idQuiz) {
            return idQuiz.stream().map(lesQuiz::get).filter(Objects::nonNull).toList();
        }

        @Override
        public List<QuizDecrit> listerDeLEnseignant(Long idEnseignant) {
            return lesQuiz.values().stream().filter(q -> idEnseignant.equals(proprietaireQuiz.get(q.idQuiz())))
                    .toList();
        }
    }

    private class Journal_ implements JournalEvenements {
        @Override
        public void evenement(String nom, Map<String, Object> champs) {
            evenements.add(nom);
            champsEvenements.add(champs);
        }

        @Override
        public void regleRefusee(String nom, Map<String, Object> champs) {
            refus.add(nom);
        }

        @Override
        public void actionSensible(String nom, Map<String, Object> champs) {
            actionsSensibles.add(nom);
            champsSensibles.add(champs);
        }
    }
}

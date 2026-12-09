package fr.iutmontreuil.quizzard.features.classement.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Classement d'un enseignant (UC10) : un nom et les quiz qu'il relie, éventuellement de cours différents. Il est
 * simple s'il relie un seul quiz, cumulé s'il en relie plusieurs. Les lignes ne sont jamais stockées : elles se
 * calculent à la lecture ({@link ClassementCumule}), si bien que relier ou délier un quiz recalcule le classement.
 * <p>
 * Invariants : nom de 1 à {@value #NOM_MAX} caractères après retrait des espaces autour, au moins un quiz relié
 * (cahier des charges §3.3.1.4, « Au moins un quiz doit exister »). Que les quiz appartiennent à l'enseignant est
 * vérifié par le cas d'usage, qui seul peut lire la base.
 */
public final class Classement {

    /** Longueur maximale du nom (colonne {@code classement.nom}). */
    public static final int NOM_MAX = 150;

    private Long idClassement;
    private final Long idEnseignant;
    private String nom;
    private SortedSet<Long> idQuiz;

    private Classement(Long idClassement, Long idEnseignant, String nom, SortedSet<Long> idQuiz) {
        this.idClassement = idClassement;
        this.idEnseignant = Objects.requireNonNull(idEnseignant);
        this.nom = nom;
        this.idQuiz = idQuiz;
    }

    /**
     * Nouveau classement, pas encore enregistré. Les doublons de {@code idQuiz} sont ignorés.
     *
     * @throws NomClassementInvalideException nom absent, vide ou trop long (422)
     * @throws ClassementSansQuizException    aucun quiz relié (422)
     */
    public static Classement creer(Long idEnseignant, String nom, Collection<Long> idQuiz) {
        return new Classement(null, idEnseignant, nomValide(nom), quizValides(idQuiz));
    }

    /** Classement relu en base : ses invariants ont été vérifiés à l'enregistrement. */
    public static Classement existant(Long idClassement, Long idEnseignant, String nom, Collection<Long> idQuiz) {
        return new Classement(Objects.requireNonNull(idClassement), idEnseignant, nom, new TreeSet<>(idQuiz));
    }

    /**
     * Renomme le classement et remplace ses quiz reliés (bouton « Enregistrer » d'E4).
     *
     * @return les quiz nouvellement reliés et ceux déliés
     * @throws NomClassementInvalideException nom absent, vide ou trop long (422)
     * @throws ClassementSansQuizException    aucun quiz relié (422)
     */
    public ChangementQuiz modifier(String nouveauNom, Collection<Long> nouveauxQuiz) {
        String nomVerifie = nomValide(nouveauNom);
        SortedSet<Long> quizVerifies = quizValides(nouveauxQuiz);
        TreeSet<Long> relies = new TreeSet<>(quizVerifies);
        relies.removeAll(idQuiz);
        TreeSet<Long> delies = new TreeSet<>(idQuiz);
        delies.removeAll(quizVerifies);
        nom = nomVerifie;
        idQuiz = quizVerifies;
        return new ChangementQuiz(relies, delies);
    }

    /** Identifiant donné par la base à l'enregistrement. */
    public void identifier(Long id) {
        if (idClassement != null) {
            throw new IllegalStateException("Le classement est déjà enregistré.");
        }
        idClassement = Objects.requireNonNull(id);
    }

    /** Vrai si le classement additionne plusieurs quiz. */
    public boolean cumule() {
        return idQuiz.size() > 1;
    }

    public Long idClassement() {
        return idClassement;
    }

    public Long idEnseignant() {
        return idEnseignant;
    }

    public String nom() {
        return nom;
    }

    /** Quiz reliés, triés par identifiant. */
    public SortedSet<Long> idQuiz() {
        return Collections.unmodifiableSortedSet(idQuiz);
    }

    private static String nomValide(String nom) {
        String nettoye = nom == null ? "" : nom.strip();
        if (nettoye.isEmpty() || nettoye.length() > NOM_MAX) {
            throw new NomClassementInvalideException();
        }
        return nettoye;
    }

    private static SortedSet<Long> quizValides(Collection<Long> idQuiz) {
        if (idQuiz == null || idQuiz.isEmpty()) {
            throw new ClassementSansQuizException();
        }
        if (idQuiz.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Identifiant de quiz nul.");
        }
        return new TreeSet<>(idQuiz);
    }

    /**
     * Effet d'une modification sur les quiz reliés.
     *
     * @param relies quiz qui n'étaient pas reliés et le sont maintenant
     * @param delies quiz qui étaient reliés et ne le sont plus
     */
    public record ChangementQuiz(SortedSet<Long> relies, SortedSet<Long> delies) {

        public ChangementQuiz {
            relies = Collections.unmodifiableSortedSet(new TreeSet<>(relies));
            delies = Collections.unmodifiableSortedSet(new TreeSet<>(delies));
        }
    }
}

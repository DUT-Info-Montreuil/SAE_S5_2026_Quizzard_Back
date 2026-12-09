package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import fr.iutmontreuil.quizzard.features.seance.domain.Motif;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;

/**
 * Contenu d'une question (UC4) : son type, son énoncé et la liste de réponses attendues propre au type. Objet de
 * valeur : deux contenus égaux décrivent la même question, ce qui rend l'enregistrement idempotent.
 * <p>
 * Les constructeurs des records acceptent les valeurs déjà enregistrées ; une saisie de l'enseignant passe par
 * {@link #creer}, qui contrôle les bornes (proposées par le dossier de conception, à valider avec le client).
 */
public sealed interface ContenuQuestion permits ContenuQuestion.ContenuQcm, ContenuQuestion.ContenuRelier,
        ContenuQuestion.ContenuLibre {

    int ENONCE_MAX = 1000;
    int PROPOSITIONS_MAX = 10;
    int LIBELLE_MAX = 500;
    int PAIRES_MAX = 10;
    int ELEMENT_MAX = 300;
    int MOTIFS_MAX = 20;

    TypeQuestion type();

    String enonce();

    /** Nombre de réponses attendues : propositions, paires ou motifs. */
    int nbElements();

    /** Ce qui manque pour que la question puisse être jouée ; mêmes règles que le lancement du quiz (UC7). */
    Completude completude();

    /** Contenu d'une question QCM. Les propositions sont dans leur ordre d'affichage : le rang est l'indice + 1. */
    record ContenuQcm(String enonce, List<PropositionSaisie> propositions) implements ContenuQuestion {

        public ContenuQcm {
            enonce = Objects.requireNonNullElse(enonce, "");
            propositions = List.copyOf(propositions);
        }

        @Override
        public TypeQuestion type() {
            return TypeQuestion.QCM;
        }

        @Override
        public int nbElements() {
            return propositions.size();
        }

        @Override
        public Completude completude() {
            List<String> manques = manquesEnonce(enonce);
            if (propositions.size() < 2) {
                manques.add("Ajoutez au moins 2 propositions.");
            }
            if (propositions.stream().noneMatch(PropositionSaisie::estCorrecte)) {
                manques.add("Cochez au moins une bonne réponse.");
            }
            return Completude.de(manques);
        }
    }

    /** Contenu d'une question « points à relier ». */
    record ContenuRelier(String enonce, List<PaireSaisie> paires) implements ContenuQuestion {

        public ContenuRelier {
            enonce = Objects.requireNonNullElse(enonce, "");
            paires = List.copyOf(paires);
        }

        @Override
        public TypeQuestion type() {
            return TypeQuestion.POINTS_A_RELIER;
        }

        @Override
        public int nbElements() {
            return paires.size();
        }

        @Override
        public Completude completude() {
            List<String> manques = manquesEnonce(enonce);
            if (paires.size() < 2) {
                manques.add("Ajoutez au moins 2 paires.");
            }
            return Completude.de(manques);
        }
    }

    /** Contenu d'une question à réponse libre. */
    record ContenuLibre(String enonce, List<MotifSaisi> motifs) implements ContenuQuestion {

        public ContenuLibre {
            enonce = Objects.requireNonNullElse(enonce, "");
            motifs = List.copyOf(motifs);
        }

        @Override
        public TypeQuestion type() {
            return TypeQuestion.REPONSE_LIBRE;
        }

        @Override
        public int nbElements() {
            return motifs.size();
        }

        @Override
        public Completude completude() {
            List<String> manques = manquesEnonce(enonce);
            if (motifs.isEmpty()) {
                manques.add("Ajoutez au moins un motif de réponse.");
            }
            return Completude.de(manques);
        }
    }

    /**
     * Contenu saisi par l'enseignant. Seule la liste du type choisi est acceptée ; les autres doivent être absentes
     * ou vides. Une question incomplète (énoncé vide, liste trop courte) est acceptée comme brouillon.
     *
     * @param verificateur moteur des motifs, à temps linéaire (DESIGN.md §5), qui dit si une expression compile
     * @throws ContenuInvalideException énoncé, libellé ou élément trop long ou vide, trop d'éléments, doublon, liste
     *                                  d'un autre type
     * @throws MotifInvalideException   expression régulière qui ne compile pas
     */
    static ContenuQuestion creer(TypeQuestion type, String enonce, List<PropositionSaisie> propositions,
                                 List<PaireSaisie> paires, List<MotifSaisi> motifs, VerificateurMotif verificateur) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(verificateur);
        List<PropositionSaisie> listePropositions = Objects.requireNonNullElse(propositions, List.of());
        List<PaireSaisie> listePaires = Objects.requireNonNullElse(paires, List.of());
        List<MotifSaisi> listeMotifs = Objects.requireNonNullElse(motifs, List.of());

        String enonceNettoye = enonce == null ? "" : enonce.strip();
        if (enonceNettoye.length() > ENONCE_MAX) {
            throw new ContenuInvalideException("enonce", "L'énoncé fait 1 000 caractères au plus.");
        }
        refuserAutreListe(type, TypeQuestion.QCM, listePropositions, "propositions");
        refuserAutreListe(type, TypeQuestion.POINTS_A_RELIER, listePaires, "paires");
        refuserAutreListe(type, TypeQuestion.REPONSE_LIBRE, listeMotifs, "motifs");

        return switch (type) {
            case QCM -> new ContenuQcm(enonceNettoye, propositions(listePropositions));
            case POINTS_A_RELIER -> new ContenuRelier(enonceNettoye, paires(listePaires));
            case REPONSE_LIBRE -> new ContenuLibre(enonceNettoye, motifs(listeMotifs, verificateur));
        };
    }

    /**
     * Contrôle un motif seul : longueur, puis compilation pour une expression régulière. Sert aussi au test d'un
     * exemple (élément 13 de E3).
     *
     * @param champ champ désigné par l'erreur ({@code motifs[0].motif} ou {@code motif})
     */
    static MotifSaisi controlerMotif(MotifSaisi motif, String champ, VerificateurMotif verificateur) {
        Objects.requireNonNull(motif.modeMotif());
        String texte = motif.motif() == null ? "" : motif.motif();
        if (texte.isBlank()) {
            throw new ContenuInvalideException(champ, "Le motif est obligatoire.");
        }
        if (texte.length() > Motif.LONGUEUR_MAX) {
            throw new ContenuInvalideException(champ, "Un motif fait 500 caractères au plus.");
        }
        if (!verificateur.estValide(new Motif(texte, motif.modeMotif()))) {
            throw new MotifInvalideException(champ);
        }
        return new MotifSaisi(texte, motif.modeMotif());
    }

    private static List<String> manquesEnonce(String enonce) {
        List<String> manques = new ArrayList<>();
        if (enonce.isBlank()) {
            manques.add("Saisissez l'énoncé de la question.");
        }
        return manques;
    }

    private static void refuserAutreListe(TypeQuestion type, TypeQuestion typeDeLaListe, List<?> liste,
                                          String champ) {
        if (type != typeDeLaListe && !liste.isEmpty()) {
            throw new ContenuInvalideException(champ, "Cette liste ne correspond pas au type de la question.");
        }
    }

    private static List<PropositionSaisie> propositions(List<PropositionSaisie> saisies) {
        if (saisies.size() > PROPOSITIONS_MAX) {
            throw new ContenuInvalideException("propositions", "10 propositions au plus.");
        }
        List<PropositionSaisie> resultat = new ArrayList<>();
        Set<String> vus = new HashSet<>();
        Set<Long> images = new HashSet<>();
        for (int i = 0; i < saisies.size(); i++) {
            String champ = "propositions[" + i + "].libelle";
            Long idImage = saisies.get(i).idImage();
            // Une proposition a du texte, une image, ou les deux (ticket 145) ; sans image, le texte est obligatoire.
            String libelle = idImage != null && estVide(saisies.get(i).libelle()) ? ""
                    : texte(saisies.get(i).libelle(), champ, LIBELLE_MAX, "Le libellé", "500 caractères au plus.");
            // Deux propositions à image se distinguent par leur image : seul le texte seul est comparé.
            if (idImage == null && !vus.add(cle(libelle))) {
                throw new ContenuInvalideException(champ, "Cette proposition est déjà dans la liste.");
            }
            if (idImage != null && !images.add(idImage)) {
                throw new ContenuInvalideException("propositions[" + i + "].idImage",
                        "Cette image illustre déjà une autre proposition.");
            }
            resultat.add(new PropositionSaisie(libelle, saisies.get(i).estCorrecte(), idImage));
        }
        return resultat;
    }

    private static List<PaireSaisie> paires(List<PaireSaisie> saisies) {
        if (saisies.size() > PAIRES_MAX) {
            throw new ContenuInvalideException("paires", "10 paires au plus.");
        }
        List<PaireSaisie> resultat = new ArrayList<>();
        Set<String> gauches = new HashSet<>();
        Set<String> droits = new HashSet<>();
        for (int i = 0; i < saisies.size(); i++) {
            String champGauche = "paires[" + i + "].elementGauche";
            String champDroit = "paires[" + i + "].elementDroit";
            String gauche = texte(saisies.get(i).elementGauche(), champGauche, ELEMENT_MAX, "L'élément",
                    "300 caractères au plus.");
            String droit = texte(saisies.get(i).elementDroit(), champDroit, ELEMENT_MAX, "L'élément",
                    "300 caractères au plus.");
            if (!gauches.add(cle(gauche))) {
                throw new ContenuInvalideException(champGauche, "Cet élément de gauche est déjà dans la liste.");
            }
            if (!droits.add(cle(droit))) {
                throw new ContenuInvalideException(champDroit, "Cet élément de droite est déjà dans la liste.");
            }
            resultat.add(new PaireSaisie(gauche, droit));
        }
        return resultat;
    }

    private static List<MotifSaisi> motifs(List<MotifSaisi> saisis, VerificateurMotif verificateur) {
        if (saisis.size() > MOTIFS_MAX) {
            throw new ContenuInvalideException("motifs", "20 motifs au plus.");
        }
        List<MotifSaisi> resultat = new ArrayList<>();
        Set<MotifSaisi> vus = new HashSet<>();
        for (int i = 0; i < saisis.size(); i++) {
            String champ = "motifs[" + i + "].motif";
            MotifSaisi motif = controlerMotif(saisis.get(i), champ, verificateur);
            if (!vus.add(motif)) {
                throw new ContenuInvalideException(champ, "Ce motif est déjà dans la liste.");
            }
            resultat.add(motif);
        }
        return resultat;
    }

    private static boolean estVide(String texte) {
        return texte == null || texte.isBlank();
    }

    /** Texte obligatoire, sans espaces autour, de {@code max} caractères au plus. */
    private static String texte(String saisi, String champ, int max, String nom, String messageTropLong) {
        String nettoye = saisi == null ? "" : saisi.strip();
        if (nettoye.isEmpty()) {
            throw new ContenuInvalideException(champ, nom + " est obligatoire.");
        }
        if (nettoye.length() > max) {
            throw new ContenuInvalideException(champ, messageTropLong);
        }
        return nettoye;
    }

    /** Deux libellés qui ne diffèrent que par la casse sont des doublons. */
    private static String cle(String texte) {
        return texte.toLowerCase(Locale.ROOT);
    }
}

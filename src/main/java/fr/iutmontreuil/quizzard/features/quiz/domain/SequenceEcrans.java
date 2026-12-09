package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Écrans intermédiaires d'une question (UC14, élément 16 de E3), dans leur ordre d'affichage : au plus trois, chaque
 * type au plus une fois, rangs 1, 2, 3 sans trou, délais de 0 à 30 s qui augmentent avec le rang.
 * <p>
 * Le constructeur accepte les écrans déjà enregistrés et les trie par rang ; une saisie de l'enseignant passe par
 * {@link #de}, qui contrôle tout.
 */
public record SequenceEcrans(List<EcranIntermediaire> ecrans) {

    public static final int NOMBRE_MAXIMUM = 3;

    /** Aucun écran : la question close reste affichée jusqu'à la suivante. */
    public static final SequenceEcrans VIDE = new SequenceEcrans(List.of());

    /** Écrans d'une question créée (maquette de E3) : la bonne réponse à la clôture, la répartition 3 s après. */
    public static final SequenceEcrans PAR_DEFAUT = new SequenceEcrans(List.of(
            new EcranIntermediaire(TypeEcran.BONNE_REPONSE, 1, 0, Map.of()),
            new EcranIntermediaire(TypeEcran.REPARTITION, 2, 3,
                    Map.of(EcranIntermediaire.AFFICHER_POURCENTAGES, true))));

    public SequenceEcrans {
        ecrans = ecrans.stream().sorted(Comparator.comparingInt(EcranIntermediaire::rang)).toList();
    }

    /**
     * Écrans saisis par l'enseignant. Le champ fautif de l'erreur est relatif à la liste ({@code ecrans[1].rang}) :
     * l'appelant le préfixe par la place de la question ({@link EcransInvalidesException#sous}).
     *
     * @param saisis écrans dans l'ordre de la requête ; {@code null} vaut une liste vide
     * @throws EcransInvalidesException écran en double, type inconnu, rang ou délai invalide, paramètres invalides
     */
    public static SequenceEcrans de(List<EcranSaisi> saisis) {
        if (saisis == null || saisis.isEmpty()) {
            return VIDE;
        }
        if (saisis.size() > NOMBRE_MAXIMUM) {
            throw new EcransInvalidesException("ecrans", "3 écrans au plus par question.");
        }
        Set<TypeEcran> types = EnumSet.noneOf(TypeEcran.class);
        Set<Integer> rangs = new HashSet<>();
        List<EcranIntermediaire> ecrans = new ArrayList<>();
        for (int j = 0; j < saisis.size(); j++) {
            EcranSaisi saisi = saisis.get(j);
            String chemin = "ecrans[" + j + "]";
            if (saisi == null) {
                throw new EcransInvalidesException(chemin, "Écran absent.");
            }
            TypeEcran type = type(saisi.typeEcran(), chemin);
            if (!types.add(type)) {
                throw new EcransInvalidesException(chemin + ".typeEcran", "Chaque écran ne s'affiche qu'une fois.");
            }
            Integer rang = saisi.rang();
            if (rang == null || rang < 1 || rang > saisis.size() || !rangs.add(rang)) {
                throw new EcransInvalidesException(chemin + ".rang",
                        "Les rangs vont de 1 à " + saisis.size() + ", sans doublon.");
            }
            Integer delai = saisi.delaiApresClotureSec();
            if (delai == null || delai < 0 || delai > EcranIntermediaire.DELAI_MAXIMUM_SEC) {
                throw new EcransInvalidesException(chemin + ".delaiApresClotureSec",
                        "Le délai après la clôture va de 0 à 30 s.");
            }
            ecrans.add(new EcranIntermediaire(type, rang, delai,
                    parametres(type, saisi.parametres(), chemin + ".parametres")));
        }
        SequenceEcrans sequence = new SequenceEcrans(ecrans);
        verifierDelaisCroissants(sequence, saisis);
        return sequence;
    }

    /** Délai du dernier écran après la clôture, 0 sans écran. */
    public int dernierDelaiSec() {
        return ecrans.isEmpty() ? 0 : ecrans.getLast().delaiApresClotureSec();
    }

    public int nombre() {
        return ecrans.size();
    }

    private static TypeEcran type(String saisi, String chemin) {
        if (saisi != null) {
            for (TypeEcran type : TypeEcran.values()) {
                if (type.name().equals(saisi)) {
                    return type;
                }
            }
        }
        throw new EcransInvalidesException(chemin + ".typeEcran", "Type d'écran inconnu.");
    }

    /** Chaque écran s'affiche strictement après le précédent, pour rester visible (règle à valider). */
    private static void verifierDelaisCroissants(SequenceEcrans sequence, List<EcranSaisi> saisis) {
        List<EcranIntermediaire> tries = sequence.ecrans();
        for (int k = 1; k < tries.size(); k++) {
            if (tries.get(k).delaiApresClotureSec() <= tries.get(k - 1).delaiApresClotureSec()) {
                int rang = tries.get(k).rang();
                int j = 0;
                while (!saisis.get(j).rang().equals(rang)) {
                    j++;
                }
                throw new EcransInvalidesException("ecrans[" + j + "].delaiApresClotureSec",
                        "Le délai augmente avec le rang de l'écran.");
            }
        }
    }

    /**
     * Paramètres contrôlés et complétés par les valeurs par défaut : seules les clés prévues pour le type sont
     * acceptées, ce qui borne aussi leur taille (moins de 1 Ko).
     */
    private static Map<String, Object> parametres(TypeEcran type, Map<String, Object> saisis, String chemin) {
        Map<String, Object> recus = saisis == null ? Map.of() : saisis;
        Map<String, Object> resultat = new LinkedHashMap<>();
        switch (type) {
            case BONNE_REPONSE -> verifierCles(recus, Set.of(), chemin);
            case REPARTITION -> {
                verifierCles(recus, Set.of(EcranIntermediaire.AFFICHER_POURCENTAGES), chemin);
                Object valeur = recus.getOrDefault(EcranIntermediaire.AFFICHER_POURCENTAGES, true);
                if (!(valeur instanceof Boolean afficher)) {
                    throw new EcransInvalidesException(chemin + "." + EcranIntermediaire.AFFICHER_POURCENTAGES,
                            "Valeur attendue : vrai ou faux.");
                }
                resultat.put(EcranIntermediaire.AFFICHER_POURCENTAGES, afficher);
            }
            case CLASSEMENT -> {
                verifierCles(recus, Set.of(EcranIntermediaire.NB_LIGNES), chemin);
                Object valeur = recus.getOrDefault(EcranIntermediaire.NB_LIGNES,
                        EcranIntermediaire.NB_LIGNES_PAR_DEFAUT);
                Integer nbLignes = entier(valeur);
                if (nbLignes == null || nbLignes < EcranIntermediaire.NB_LIGNES_MINIMUM
                        || nbLignes > EcranIntermediaire.NB_LIGNES_MAXIMUM) {
                    throw new EcransInvalidesException(chemin + "." + EcranIntermediaire.NB_LIGNES,
                            "Le classement affiche de 3 à 10 lignes.");
                }
                resultat.put(EcranIntermediaire.NB_LIGNES, nbLignes);
            }
        }
        return resultat;
    }

    /** La clé fautive n'est recopiée ni dans le champ ni dans le message : c'est un texte libre reçu. */
    private static void verifierCles(Map<String, Object> recus, Set<String> prevues, String chemin) {
        if (!prevues.containsAll(recus.keySet())) {
            throw new EcransInvalidesException(chemin, "Paramètre non prévu pour cet écran.");
        }
    }

    /** Entier sans partie décimale, quelle que soit la classe choisie par le lecteur JSON ; {@code null} sinon. */
    private static Integer entier(Object valeur) {
        if (valeur instanceof Integer i) {
            return i;
        }
        if (valeur instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
            return l.intValue();
        }
        return null;
    }
}

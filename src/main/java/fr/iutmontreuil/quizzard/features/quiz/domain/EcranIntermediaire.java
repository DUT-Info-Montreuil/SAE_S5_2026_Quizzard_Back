package fr.iutmontreuil.quizzard.features.quiz.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Écran projeté après la clôture d'une question (UC14), à {@code delaiApresClotureSec} secondes de la clôture.
 * <p>
 * Paramètres par type : {@code CLASSEMENT} {@code nbLignes} (3 à 10, 5 par défaut) ; {@code REPARTITION}
 * {@code afficherPourcentages} (vrai par défaut) ; {@code BONNE_REPONSE} aucun. Ils sont contrôlés et complétés par
 * {@link SequenceEcrans#de} ; le constructeur accepte les valeurs déjà enregistrées.
 *
 * @param rang       ordre d'affichage parmi les écrans de la question, à partir de 1
 * @param parametres réglages propres au type, jamais {@code null}
 */
public record EcranIntermediaire(TypeEcran type, int rang, int delaiApresClotureSec, Map<String, Object> parametres) {

    /** Bornes proposées par le dossier de conception, à valider avec le client. */
    public static final int DELAI_MAXIMUM_SEC = 30;
    public static final String NB_LIGNES = "nbLignes";
    public static final int NB_LIGNES_MINIMUM = 3;
    public static final int NB_LIGNES_MAXIMUM = 10;
    public static final int NB_LIGNES_PAR_DEFAUT = 5;
    public static final String AFFICHER_POURCENTAGES = "afficherPourcentages";

    public EcranIntermediaire {
        Objects.requireNonNull(type);
        parametres = parametres == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(parametres));
    }
}

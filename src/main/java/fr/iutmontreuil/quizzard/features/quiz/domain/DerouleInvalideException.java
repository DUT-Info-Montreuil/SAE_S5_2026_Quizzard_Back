package fr.iutmontreuil.quizzard.features.quiz.domain;

import fr.iutmontreuil.quizzard.shared.domain.ExceptionDonneesInvalides;

/**
 * Réglage du quiz refusé (UC14) : délai de passage hors bornes, absent en automatique ou présent en manuel ;
 * affichage du cours inconnu. 422 {@code DEROULE_INVALIDE}, sur le champ fautif, que E3 affiche sous l'élément
 * concerné.
 */
public class DerouleInvalideException extends ExceptionDonneesInvalides {

    public static final String CODE = "DEROULE_INVALIDE";

    private DerouleInvalideException(String champ, String message) {
        super(champ, message);
    }

    /** Passage automatique sans délai, ou délai hors de [3, 60]. */
    public static DerouleInvalideException delaiHorsBornes() {
        return new DerouleInvalideException("delaiPassageAutoSec", "Le délai de passage va de 3 à 60 s.");
    }

    /** Délai envoyé avec un passage manuel. */
    public static DerouleInvalideException delaiSansPassageAutomatique() {
        return new DerouleInvalideException("delaiPassageAutoSec",
                "Pas de délai de passage quand le passage est manuel.");
    }

    /** Affichage du cours absent ou autre que {@code PROJETE_SEUL} et {@code AUSSI_ETUDIANTS}. */
    public static DerouleInvalideException affichageInconnu() {
        return new DerouleInvalideException("affichageCours", "Affichage du cours inconnu.");
    }

    @Override
    public String code() {
        return CODE;
    }
}

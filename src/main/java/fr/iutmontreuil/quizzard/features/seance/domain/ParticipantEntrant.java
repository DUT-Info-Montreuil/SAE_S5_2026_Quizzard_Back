package fr.iutmontreuil.quizzard.features.seance.domain;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * Étudiant présent dans une séance. Un participant n'existe que dans une séance.
 * <p>
 * Dans un quiz non noté, il entre sans compte : aucune identité, {@code identiteVerifiee} faux. Dans un quiz noté, son
 * identité est lue dans l'annuaire, ou déclarée si l'annuaire ne répond pas (UC15).
 * <p>
 * Le jeton du participant n'est jamais conservé : seule son empreinte SHA-256 l'est. {@link #toString()} ne
 * montre ni le pseudonyme, ni l'identité, ni l'empreinte.
 */
public final class ParticipantEntrant {

    private static final Pattern EMPREINTE = Pattern.compile("[0-9a-f]{64}");

    private final Long idParticipant;
    private final Long idSession;
    private final Pseudonyme pseudonyme;
    private final String empreinteJeton;
    private final int scoreTotal;
    private final IdentiteParticipant identite;
    private final LocalDateTime dateEntree;
    private final LocalDateTime derniereActivite;

    private ParticipantEntrant(Long idParticipant, Long idSession, Pseudonyme pseudonyme, String empreinteJeton,
                        int scoreTotal, IdentiteParticipant identite, LocalDateTime dateEntree,
                        LocalDateTime derniereActivite) {
        this.idParticipant = idParticipant;
        this.idSession = idSession;
        this.pseudonyme = pseudonyme;
        this.empreinteJeton = empreinteJeton;
        this.scoreTotal = scoreTotal;
        this.identite = identite;
        this.dateEntree = dateEntree;
        this.derniereActivite = derniereActivite;
    }

    /**
     * Fabrique le participant qui entre dans la séance, avec un score à 0. Il n'est pas encore enregistré
     * (pas d'identifiant) ; date d'entrée et dernière activité valent {@code maintenant}.
     *
     * @param empreinteJeton SHA-256 du jeton en hexadécimal minuscule (64 caractères)
     * @throws IllegalArgumentException si l'empreinte n'a pas 64 caractères hexadécimaux : erreur de
     *                                  programmation, car elle vient du générateur de jetons
     */
    public static ParticipantEntrant rejoindre(Long idSession, Pseudonyme pseudonyme, String empreinteJeton,
                                        LocalDateTime maintenant) {
        return entrer(idSession, pseudonyme, null, empreinteJeton, maintenant);
    }

    /**
     * Fabrique le participant d'un quiz noté, avec son identité : mêmes règles que {@link #rejoindre}.
     *
     * @throws IllegalArgumentException si l'empreinte n'a pas 64 caractères hexadécimaux
     */
    public static ParticipantEntrant rejoindreQuizNote(Long idSession, Pseudonyme pseudonyme,
                                        IdentiteParticipant identite, String empreinteJeton,
                                        LocalDateTime maintenant) {
        return entrer(idSession, pseudonyme, identite, empreinteJeton, maintenant);
    }

    private static ParticipantEntrant entrer(Long idSession, Pseudonyme pseudonyme, IdentiteParticipant identite,
                                        String empreinteJeton, LocalDateTime maintenant) {
        if (empreinteJeton == null || !EMPREINTE.matcher(empreinteJeton).matches()) {
            throw new IllegalArgumentException("L'empreinte du jeton doit faire 64 caractères hexadécimaux minuscules.");
        }
        return new ParticipantEntrant(null, idSession, pseudonyme, empreinteJeton, 0, identite, maintenant,
                maintenant);
    }

    /** Reconstitue un participant déjà enregistré (adaptateur de persistance). */
    public static ParticipantEntrant reconstituer(Long idParticipant, Long idSession, Pseudonyme pseudonyme,
                                           String empreinteJeton, int scoreTotal, IdentiteParticipant identite,
                                           LocalDateTime dateEntree, LocalDateTime derniereActivite) {
        return new ParticipantEntrant(idParticipant, idSession, pseudonyme, empreinteJeton, scoreTotal, identite,
                dateEntree, derniereActivite);
    }

    /** Le même participant, avec l'identifiant attribué à l'enregistrement. */
    public ParticipantEntrant avecIdentifiant(Long id) {
        return new ParticipantEntrant(id, idSession, pseudonyme, empreinteJeton, scoreTotal, identite, dateEntree,
                derniereActivite);
    }

    public Long idParticipant() {
        return idParticipant;
    }

    public Long idSession() {
        return idSession;
    }

    public Pseudonyme pseudonyme() {
        return pseudonyme;
    }

    public String empreinteJeton() {
        return empreinteJeton;
    }

    public int scoreTotal() {
        return scoreTotal;
    }

    /** Identité du participant, ou {@code null} dans un quiz non noté. */
    public IdentiteParticipant identite() {
        return identite;
    }

    public boolean identiteVerifiee() {
        return identite != null && identite.verifiee();
    }

    public LocalDateTime dateEntree() {
        return dateEntree;
    }

    public LocalDateTime derniereActivite() {
        return derniereActivite;
    }

    @Override
    public String toString() {
        return "ParticipantEntrant[idParticipant=" + idParticipant + ", idSession=" + idSession + "]";
    }
}

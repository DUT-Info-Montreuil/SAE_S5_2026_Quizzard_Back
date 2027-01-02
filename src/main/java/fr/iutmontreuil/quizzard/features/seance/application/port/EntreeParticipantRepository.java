package fr.iutmontreuil.quizzard.features.seance.application.port;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantEntrant;
import fr.iutmontreuil.quizzard.features.seance.domain.Pseudonyme;

/** Port de persistance des participants, implémenté en infrastructure. */
public interface EntreeParticipantRepository {

    /** Vrai si un participant de la séance porte déjà ce pseudonyme (comparaison à l'identique). */
    boolean existePseudonyme(Long idSession, Pseudonyme pseudonyme);

    /** Les pseudonymes déjà utilisés dans la séance (300 au plus, hypothèse du cahier des charges). */
    Set<String> pseudonymesDeLaSession(Long idSession);

    /**
     * Enregistre le participant et force l'écriture, pour qu'une erreur de base soit détectée avant la fin
     * du cas d'usage.
     *
     * @return le participant avec son identifiant
     * @throws fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeDejaPrisException si la contrainte
     *         d'unicité (séance, pseudonyme) est violée, par exemple quand deux étudiants envoient le même
     *         pseudonyme au même instant
     */
    ParticipantEntrant enregistrer(ParticipantEntrant participant);

    /** Le participant de la séance qui porte cet identifiant de l'IUT, vérifié ou non (UC15). */
    Optional<ParticipantEntrant> trouverParIdentifiant(Long idSession, IdentifiantIut identifiant);

    /**
     * Remplace l'empreinte du jeton et la date de dernière activité ; l'ancien jeton devient inconnu. Seules ces deux
     * colonnes sont écrites : réécrire la ligne pourrait effacer des points ajoutés au même instant.
     */
    void remplacerJeton(Long idParticipant, String empreinteJeton, LocalDateTime maintenant);

    /** Nombre de participants de la séance. */
    int compter(Long idSession);
}
